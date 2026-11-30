import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { MOCK_BOOKS, type BookItem, type ChapterItem, type ChapterRange } from '../data/mockData';
import { enqueueChapters, getBookSynthesisSummary, getChapterScope } from '../data/chapterQueue';
import { readCatalogBook, readLocalBook } from '../data/localBooks';
import { withVoice } from '../data/bookCasting';
import { chapterText, defaultNarrator, generateChapter } from '../data/audiobook';
import type { CatalogBook } from '../data/services';
import { readPreference, readStored, usePreference, writePreference, writeStored } from '../data/storage';
import { useAudioPlayback } from './useAudioPlayback';

const seedBooks = MOCK_BOOKS.map((book): BookItem => ({
  ...book,
  sourceLabel: '示例节选',
  lastActiveText: '示例藏书',
  audioReadyChapters: 0,
  hasMultiVoice: false,
  lastCastRange: undefined,
  chapters: book.chapters.map((chapter) => ({
    ...chapter,
    paragraphs: chapterText(book, chapter),
    status: 'queued',
    genPercent: undefined,
    generationScheduled: false,
    cues: undefined,
  })),
}));

function initialBookId() {
  return new URLSearchParams(location.search).get('book') ?? readPreference('active-book', seedBooks[0].id);
}

function listeningChapter(book: BookItem) {
  return book.chapters.find((chapter) => chapter.index === book.listeningChapterIndex)
    ?? book.chapters.find((chapter) => chapter.status === 'ready')
    ?? book.chapters.find((chapter) => chapter.index === book.currentChapterIndex)
    ?? book.chapters[0];
}

function message(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback;
}

interface UseAudiobookStateOptions {
  emptyMode: boolean;
  showToast: (msg: string) => void;
}

export function useAudiobookState({ emptyMode, showToast }: UseAudiobookStateOptions) {
  const [books, setBooks] = useState(seedBooks);
  const [hydrated, setHydrated] = useState(false);
  const booksRef = useRef(books);
  booksRef.current = books;
  const [activeBookId, setActiveBookId] = usePreference('active-book', initialBookId);
  const [playingBookId, setPlayingBookId] = usePreference('playing-book', () => readPreference('playing-book', initialBookId()));
  const [playRequested, setPlayRequested] = useState(false);
  const [speed, setSpeed] = usePreference('speed', () => readPreference('speed', 1));
  const [sleepTimer, setSleepTimer] = useState('关闭');
  const [dismissedRecoveryIds, setDismissedRecoveryIds] = usePreference<string[]>(
    'dismissed-recovery', () => readPreference('dismissed-recovery', []),
  );
  const importJobs = useRef(new Map<string, Promise<void>>());

  useEffect(() => {
    let cancelled = false;
    void readStored<BookItem[]>('books').then((saved) => {
      if (cancelled) return;
      if (saved?.length) {
        setBooks((current) => [...saved, ...current.filter((book) => !saved.some((item) => item.id === book.id))]);
      }
      setHydrated(true);
    }).catch(() => {
      if (cancelled) return;
      showToast('无法打开本地书架存储');
    });
    return () => { cancelled = true; };
  }, [showToast]);

  useEffect(() => {
    if (!hydrated) return;
    void writeStored('books', books).catch(() => showToast('无法保存书架，请检查浏览器存储空间'));
  }, [books, hydrated, showToast]);

  const activeBook = useMemo(() => books.find((book) => book.id === activeBookId) ?? books[0], [books, activeBookId]);
  const playingBook = useMemo(() => books.find((book) => book.id === playingBookId) ?? activeBook, [books, playingBookId, activeBook]);
  const activeChapter = listeningChapter(playingBook);
  const activeChapterIndex = activeChapter?.index;
  const positionKey = `audio:${playingBook.id}:${activeChapterIndex}`;
  const currentJob = books.find((book) => book.chapters.some((chapter) => chapter.generationScheduled && chapter.status === 'generating'))
    ?? books.find((book) => book.chapters.some((chapter) => chapter.generationScheduled));
  const currentJobId = currentJob?.id;
  const currentJobChapterIndex = currentJob?.chapters.find((chapter) => chapter.generationScheduled && chapter.status === 'generating')?.index
    ?? currentJob?.chapters.find((chapter) => chapter.generationScheduled && chapter.index === currentJob.listeningChapterIndex)?.index
    ?? currentJob?.chapters.find((chapter) => chapter.generationScheduled)?.index;
  const [jobProgress, setJobProgress] = useState<{ bookId: string; chapterIndex: number; percent: number }>();

  const updateChapter = useCallback((bookId: string, chapterIndex: number, patch: Partial<ChapterItem>) => {
    setBooks((items) => items.map((book) => {
      if (book.id !== bookId) return book;
      const chapters = book.chapters.map((chapter) => chapter.index === chapterIndex ? { ...chapter, ...patch } : chapter);
      return { ...book, chapters, audioReadyChapters: chapters.filter((chapter) => chapter.status === 'ready').length };
    }));
  }, []);

  useEffect(() => {
    if (!hydrated || !currentJobId || currentJobChapterIndex === undefined) return;
    const book = booksRef.current.find((item) => item.id === currentJobId);
    const chapter = book?.chapters.find((item) => item.index === currentJobChapterIndex);
    if (!book || !chapter) return;
    const controller = new AbortController();
    updateChapter(book.id, chapter.index, { status: 'generating', genPercent: 0 });
    void generateChapter(book, chapter, (percent) => {
      if (!controller.signal.aborted) setJobProgress({ bookId: book.id, chapterIndex: chapter.index, percent });
    }, controller.signal).then((result) => {
      if (controller.signal.aborted) return;
      setJobProgress(undefined);
      updateChapter(book.id, chapter.index, { ...result, status: 'ready', genPercent: 100, generationScheduled: false });
    }).catch((error) => {
      if (controller.signal.aborted) return;
      setJobProgress(undefined);
      const failure = message(error, '章节合成失败');
      updateChapter(book.id, chapter.index, {
        status: 'failed', genPercent: 0, generationScheduled: false, generationError: failure,
      });
      // Suspend the rest of this book until the user can address the failure.
      setBooks((items) => items.map((item) => item.id === book.id ? {
        ...item,
        chapters: item.chapters.map((entry) => entry.status === 'queued' ? { ...entry, generationScheduled: false } : entry),
      } : item));
      showToast(failure);
    });
    return () => controller.abort();
  }, [hydrated, currentJobId, currentJobChapterIndex, updateChapter, showToast]);

  const setListeningChapter = useCallback((bookId: string, index: number) => {
    setBooks((current) => current.map((book) => book.id === bookId && book.listeningChapterIndex !== index
      ? { ...book, listeningChapterIndex: index }
      : book));
  }, []);

  const playback = useAudioPlayback({
    positionKey,
    audioKey: activeChapter?.audioKey,
    speed,
    playing: !emptyMode && playRequested,
    onStop: () => setPlayRequested(false),
    onEnded: () => {
      if (sleepTimer === '播完本章') {
        setSleepTimer('关闭');
        setPlayRequested(false);
        showToast('本章播完，已暂停');
        return;
      }
      const next = playingBook.chapters.find((chapter) => chapter.index === (activeChapterIndex ?? 0) + 1);
      if (next && (next.audioKey || next.generationScheduled)) {
        writePreference(`audio:${playingBook.id}:${next.index}`, 0);
        setListeningChapter(playingBook.id, next.index);
      } else {
        setPlayRequested(false);
      }
    },
    onError: (failure, missing) => {
      setPlayRequested(false);
      if (missing && activeChapterIndex !== undefined) {
        updateChapter(playingBook.id, activeChapterIndex, { audioKey: undefined, status: 'failed', generationError: failure });
      }
      showToast(failure);
    },
  });

  useEffect(() => {
    const minutes = sleepTimer === '15 分钟' ? 15 : sleepTimer === '30 分钟' ? 30 : 0;
    if (!minutes) return;
    const timer = window.setTimeout(() => {
      setPlayRequested(false);
      setSleepTimer('关闭');
      showToast('定时结束，已暂停');
    }, minutes * 60_000);
    return () => window.clearTimeout(timer);
  }, [sleepTimer, showToast]);

  useEffect(() => {
    if (activeChapter?.status === 'failed' || emptyMode) setPlayRequested(false);
  }, [activeChapter?.status, emptyMode]);

  const selectBook = setActiveBookId;

  const openPlayback = useCallback((bookId: string, chapterIndex?: number) => {
    const book = booksRef.current.find((item) => item.id === bookId);
    if (!book) return;
    const chapter = chapterIndex === undefined ? listeningChapter(book) : book.chapters.find((entry) => entry.index === chapterIndex);
    if (chapter) {
      setListeningChapter(bookId, chapter.index);
      if (readPreference(`audio:${bookId}:${chapter.index}`, 0) >= chapter.durationSec) {
        if (bookId + ':' + chapter.index === playingBook.id + ':' + activeChapterIndex) playback.seek(0);
        else writePreference(`audio:${bookId}:${chapter.index}`, 0);
      }
    }
    setActiveBookId(bookId);
    setPlayingBookId(bookId);
    setPlayRequested(true);
  }, [setActiveBookId, setPlayingBookId, setListeningChapter, playingBook.id, activeChapterIndex, playback.seek]);

  const togglePlayback = useCallback(() => {
    if (playRequested) {
      setPlayRequested(false);
      return;
    }
    if (!activeChapter?.audioKey && !activeChapter?.generationScheduled) {
      showToast(activeChapter?.generationError ?? '请先为这一章生成有声内容');
      return;
    }
    if (playback.position >= activeChapter.durationSec) playback.seek(0);
    setPlayRequested(true);
  }, [activeChapter, playRequested, playback.position, playback.seek, showToast]);

  const changeChapter = useCallback((index: number, autoPlay = false) => {
    const chapter = playingBook.chapters.find((entry) => entry.index === index);
    if (!chapter?.audioKey && !chapter?.generationScheduled) return;
    if (index === activeChapterIndex) playback.seek(0);
    else {
      writePreference(`audio:${playingBook.id}:${index}`, 0);
      setListeningChapter(playingBook.id, index);
    }
    if (autoPlay) setPlayRequested(true);
  }, [playingBook, activeChapterIndex, playback.seek, setListeningChapter]);

  const updateReadingProgress = useCallback((bookId: string, chapterIndex: number, chapterTitle: string, readPercent: number) => {
    setBooks((items) => {
      const book = items.find((item) => item.id === bookId);
      if (!book || (book.currentChapterIndex === chapterIndex && book.currentChapterTitle === chapterTitle && book.readPercent === readPercent)) return items;
      return items.map((item) => item === book ? {
        ...book, currentChapterIndex: chapterIndex, currentChapterTitle: chapterTitle, readPercent,
      } : item);
    });
  }, []);

  const dismissRecovery = useCallback((bookId: string) => {
    setDismissedRecoveryIds((prev) => prev.includes(bookId) ? prev : [...prev, bookId]);
  }, [setDismissedRecoveryIds]);

  const resumeBookJob = useCallback((bookId: string) => {
    const book = booksRef.current.find((item) => item.id === bookId);
    const summary = book && getBookSynthesisSummary(book);
    if (!book || !summary || !summary.remaining) return;
    const scope = getChapterScope(book, summary.range.end, summary.range.start).filter((chapter) => chapterText(book, chapter).length > 0);
    setDismissedRecoveryIds((prev) => prev.filter((id) => id !== bookId));
    setBooks((items) => items.map((item) => item.id === bookId ? enqueueChapters(item, scope) : item));
    showToast('已继续合成');
  }, [setDismissedRecoveryIds, showToast]);

  const saveBookCast = useCallback((bookId: string, cast: BookItem['cast']) => {
    setBooks((items) => items.map((item) => item.id === bookId ? { ...item, cast } : item));
  }, []);

  const toggleLockCast = useCallback((bookId: string, charId: string) => {
    const book = booksRef.current.find((item) => item.id === bookId);
    const role = book?.cast.find((item) => item.id === charId);
    if (!book || !role) return;
    saveBookCast(bookId, book.cast.map((item) => item === role ? { ...role, locked: !role.locked } : item));
    showToast(role.locked ? `已解锁「${role.name}」声线` : `已锁定「${role.name}」跨章声线`);
  }, [saveBookCast, showToast]);

  const swapCharacterVoice = useCallback((bookId: string, charId: string, voiceId: string) => {
    const book = booksRef.current.find((item) => item.id === bookId);
    const role = book?.cast.find((item) => item.id === charId);
    const voice = role?.alternatives.find((item) => item.id === voiceId);
    if (!book || !role || !voice) return;
    saveBookCast(bookId, book.cast.map((item) => item === role ? withVoice(role, voice) : item));
    showToast(`「${role.name}」已换为 ${voice.name}，应用于后续合成`);
  }, [saveBookCast, showToast]);

  const retryChapter = useCallback((bookId: string, index: number) => {
    setBooks((items) => items.map((book) => {
      if (book.id !== bookId) return book;
      const chapter = book.chapters.find((entry) => entry.index === index && entry.status === 'failed');
      return chapter ? enqueueChapters(book, [chapter]) : book;
    }));
    showToast(`第 ${index} 章已重新加入合成队列`);
  }, [showToast]);

  const startCastJob = useCallback((
    bookId: string, range: ChapterRange, cast: BookItem['cast'], onJumpToPlayer: (id: string, chapterIndex: number) => void,
  ) => {
    const target = booksRef.current.find((item) => item.id === bookId);
    if (!target || range.end > target.totalChapters) return;
    const chapters = getChapterScope(target, range.end, range.start);
    if (!chapters.length || chapters.some((chapter) => !chapter.audioKey && !chapterText(target, chapter).length)) {
      showToast('所选范围包含无正文的章节，请选择有正文的章节');
      return;
    }
    const next = chapters.find((chapter) => chapter.index === target.currentChapterIndex) ?? chapters[0];
    const newCount = chapters.filter((chapter) => !chapter.audioKey && !chapter.generationScheduled).length;
    setDismissedRecoveryIds((prev) => prev.filter((id) => id !== bookId));
    setBooks((items) => items.map((book) => book.id === bookId ? {
      ...enqueueChapters(book, chapters),
      cast: cast.length ? cast : [defaultNarrator(book.id)],
      hasMultiVoice: true,
      lastCastRange: newCount ? range : book.lastCastRange,
    } : book));
    onJumpToPlayer(bookId, next.index);
    if (newCount > 0) showToast(`${newCount} 章已加入合成队列`);
  }, [setDismissedRecoveryIds, showToast]);

  const addBook = useCallback((book: BookItem) => {
    setBooks((current) => current.some((entry) => entry.id === book.id) ? current : [...current, book]);
    setActiveBookId(book.id);
    showToast(`已导入《${book.title}》`);
  }, [showToast, setActiveBookId]);

  const importLocalBook = useCallback(async (file: File) => {
    try {
      const book = await readLocalBook(file);
      addBook(book);
      return book;
    } catch (error) {
      showToast(message(error, '无法读取文件'));
      return null;
    }
  }, [addBook, showToast]);

  const importCatalog = useCallback(async (book: CatalogBook) => {
    const id = 'gutenberg-' + book.id;
    if (booksRef.current.some((item) => item.id === id)) return id;
    let job = importJobs.current.get(id);
    if (!job) {
      job = readCatalogBook(book).then(addBook).finally(() => importJobs.current.delete(id));
      importJobs.current.set(id, job);
    }
    await job;
    return id;
  }, [addBook]);

  const shownChapter = activeChapter && jobProgress?.bookId === playingBook.id && jobProgress.chapterIndex === activeChapter.index
    ? { ...activeChapter, genPercent: jobProgress.percent }
    : activeChapter;
  const activeCue = activeChapter?.cues?.find((cue) => playback.position >= cue.startSec && playback.position < cue.endSec);
  const currentSpeaker = playingBook.cast.find((role) => role.id === activeCue?.characterId);

  return {
    books, booksRef, activeBook, activeBookId, setActiveBookId, playingBook, activeChapter: shownChapter,
    activeCue, currentSpeaker, selectBook, openPlayback, togglePlayback, changeChapter,
    isPlaying: playback.audible, waitingForAudio: Boolean(playRequested && activeChapter?.generationScheduled), currentTimeSec: playback.position, setCurrentTimeSec: playback.seek,
    progressRatio: Math.min(1, playback.position / Math.max(1, activeChapter?.durationSec ?? 1)),
    skipBy: (delta: number) => {
      if (activeChapter?.audioKey) playback.seek(Math.max(0, Math.min(activeChapter.durationSec, playback.position + delta)));
    },
    speed, setSpeed, sleepTimer, setSleepTimer, dismissedRecoveryIds, dismissRecovery,
    updateReadingProgress, resumeBookJob, saveBookCast, toggleLockCast, swapCharacterVoice, retryChapter,
    startCastJob, importLocalBook, importCatalog,
  };
}
