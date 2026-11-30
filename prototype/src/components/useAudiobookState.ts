import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  MOCK_BOOKS,
  type BookItem,
  type ChapterItem,
  type ChapterRange,
  type DialogueCue,
} from '../data/mockData';
import {
  advanceChapterQueue,
  enqueueChapters,
  getBookSynthesisSummary,
  getChapterScope,
} from '../data/chapterQueue';
import { readLocalBook } from '../data/localBooks';
import { getBookCast, withVoice } from '../data/bookCasting';

const INITIAL_BOOK_IDS = ['mysteries', 'teyvat', 'deep-space', 'jiangnan', 'changan', 'dune'] as const;

function getInitialBookId(): string {
  const val = new URLSearchParams(window.location.search).get('book');
  return val && (INITIAL_BOOK_IDS as readonly string[]).includes(val) ? val : 'mysteries';
}

function buildGeneratedCues(book: BookItem, playback: ChapterItem): DialogueCue[] {
  const narId = `${book.id}-narrator`;
  const leadId = `${book.id}-lead`;
  const maxDur = playback.durationSec;

  if (playback.paragraphs?.length) {
    const slice = playback.paragraphs.slice(0, 5);
    const step = Math.max(1, Math.floor(maxDur / slice.length));
    return slice.map((text, idx) => ({
      startSec: idx * step,
      endSec: idx === slice.length - 1 ? maxDur : (idx + 1) * step,
      characterId: /^["“「]/.test(text) ? leadId : narId,
      text,
    }));
  }

  const t1 = Math.round(maxDur * 0.18);
  const t2 = Math.round(maxDur * 0.38);
  const t3 = Math.round(maxDur * 0.56);
  const t4 = Math.round(maxDur * 0.78);

  if (book.id === 'dune') {
    return [
      { startSec: 0, endSec: t1, characterId: narId, text: '卡尔丹的潮湿海风早已远去，厄拉科斯无垠的赤金沙海在烈日下静默延展。' },
      { startSec: t1, endSec: t2, characterId: leadId, text: '“我绝不能恐惧。恐惧是思维的杀手——当它掠过，唯我将依然屹立。”' },
      { startSec: t2, endSec: t3, characterId: narId, text: '圣母的目光穿过幽暗石厅，戈姆刺的寒芒在少年颈侧微微凝滞。' },
      { startSec: t3, endSec: t4, characterId: leadId, text: '“痛感只是神经的幻影，我看见了沙丘深处尚未降临的道路。”' },
      { startSec: t4, endSec: maxDur, characterId: narId, text: '石门之外热风呼啸而过，属于厄崔迪家族的命运齿轮自此转动。' },
    ];
  }

  return [
    { startSec: 0, endSec: t1, characterId: narId, text: '舷窗外最后一道恒星余晖隐没于星环背面，静默轨道上只剩脉冲信标的低鸣。' },
    { startSec: t1, endSec: t2, characterId: leadId, text: '“校准第七扇区频段——那不是宇宙背景噪声，是三十年前失踪舰队的应答码。”' },
    { startSec: t2, endSec: t3, characterId: narId, text: '深蓝全息星图在舰桥中央层层展开，尘封已久的航迹重新亮起微光。' },
    { startSec: t3, endSec: t4, characterId: leadId, text: '“保持低功率静默巡航，把接收阵列对准星环裂隙，听听他们留下了什么。”' },
    { startSec: t4, endSec: maxDur, characterId: narId, text: '跨越三十光年的微弱电波穿透星尘，在寂静舱室里回荡出清晰的节拍。' },
  ];
}

interface UseAudiobookStateOptions {
  emptyMode: boolean;
  showToast: (msg: string) => void;
}

export function useAudiobookState({ emptyMode, showToast }: UseAudiobookStateOptions) {
  const [books, setBooks] = useState<BookItem[]>(MOCK_BOOKS);
  const booksRef = useRef<BookItem[]>(books);
  booksRef.current = books;

  const [activeBookId, setActiveBookId] = useState<string>(getInitialBookId);
  const [playingBookId, setPlayingBookId] = useState<string>(() => {
    const initialId = getInitialBookId();
    const found = MOCK_BOOKS.find((b) => b.id === initialId);
    return found?.hasMultiVoice ? found.id : 'mysteries';
  });
  const [isPlaying, setIsPlaying] = useState<boolean>(true);
  const [currentTimeSec, setCurrentTimeSec] = useState<number>(138);
  const [speed, setSpeed] = useState<number>(1.0);
  const [sleepTimer, setSleepTimer] = useState<string>('关闭');
  const [dismissedRecoveryIds, setDismissedRecoveryIds] = useState<string[]>([]);

  const activeBook = useMemo(
    () => books.find((b) => b.id === activeBookId) ?? books[0],
    [books, activeBookId]
  );
  const playingBook = useMemo(
    () => books.find((b) => b.id === playingBookId) ?? books.find((b) => b.hasMultiVoice) ?? books[0],
    [books, playingBookId]
  );
  const hasScheduledGeneration = books.some((b) => b.chapters.some((c) => c.generationScheduled));

  const timeSecRef = useRef<number>(currentTimeSec);
  timeSecRef.current = currentTimeSec;

  useEffect(() => {
    if (emptyMode || !isPlaying) return;
    const timer = window.setInterval(() => {
      const book = booksRef.current.find((b) => b.id === playingBookId);
      if (!book?.hasMultiVoice) return;
      const chapterPos = book.chapters.findIndex((c) => c.index === book.currentChapterIndex);
      const chapter = book.chapters[chapterPos] ?? book.chapters[0];
      if (!chapter || chapter.status === 'queued' || chapter.status === 'failed') {
        setIsPlaying(false);
        return;
      }

      const maxSec = chapter.durationSec;
      const nextSec = timeSecRef.current + speed;
      if (chapter.status === 'generating') {
        if (!chapter.generationScheduled) {
          setBooks((prev) => prev.map((b) => b.id === book.id
            ? {
                ...b,
                chapters: b.chapters.map((c) => c.index === chapter.index
                  ? { ...c, generationScheduled: true }
                  : c),
              }
            : b));
        }
        const bufferedSec = Math.max(1, Math.floor(maxSec * ((chapter.genPercent ?? 72) / 100)));
        setCurrentTimeSec(Math.min(nextSec, bufferedSec));
        return;
      }
      if (nextSec < maxSec) {
        setCurrentTimeSec(nextSec);
        return;
      }
      if (sleepTimer === '播完本章') {
        setCurrentTimeSec(maxSec);
        setIsPlaying(false);
        setSleepTimer('关闭');
        showToast('本章播完，已暂停');
        return;
      }
      const next = book.chapters[chapterPos + 1];
      if (next?.index === chapter.index + 1 && (next.status === 'ready' || next.status === 'generating')) {
        setBooks((prev) => prev.map((b) => b.id === book.id
          ? { ...b, currentChapterIndex: next.index, currentChapterTitle: next.title }
          : b));
        setCurrentTimeSec(0);
      } else {
        setCurrentTimeSec(maxSec);
        setIsPlaying(false);
      }
    }, 1000);
    return () => window.clearInterval(timer);
  }, [emptyMode, isPlaying, playingBookId, speed, sleepTimer, showToast]);

  useEffect(() => {
    const minutes = sleepTimer === '15 分钟' ? 15 : sleepTimer === '30 分钟' ? 30 : 0;
    if (minutes === 0) return;
    const timer = window.setTimeout(() => {
      setIsPlaying(false);
      setSleepTimer('关闭');
      showToast('定时结束，已暂停');
    }, minutes * 60_000);
    return () => window.clearTimeout(timer);
  }, [sleepTimer, showToast]);

  useEffect(() => {
    if (!hasScheduledGeneration) return;
    const timer = window.setInterval(() => {
      setBooks((prev) => prev.map(advanceChapterQueue));
    }, 750);
    return () => window.clearInterval(timer);
  }, [hasScheduledGeneration]);

  const activeChapter =
    playingBook.chapters.find((c) => c.index === playingBook.currentChapterIndex) ??
    playingBook.chapters[0];
  const activeCue = activeChapter?.cues?.find((cue) =>
    currentTimeSec >= cue.startSec && (
      currentTimeSec < cue.endSec ||
      (currentTimeSec === cue.endSec && cue.endSec === activeChapter.durationSec)
    )
  );
  const currentSpeaker = playingBook.cast.find((c) => c.id === activeCue?.characterId);
  const progressRatio = currentTimeSec / Math.max(1, activeChapter?.durationSec ?? 360);
  const activeChapterDuration = activeChapter?.durationSec;

  const selectBook = useCallback(
    (id: string) => {
      setActiveBookId(id);
      const chosen = booksRef.current.find((b) => b.id === id);
      if (chosen?.hasMultiVoice && playingBookId !== id) {
        setPlayingBookId(id);
        setCurrentTimeSec(64);
      }
    },
    [playingBookId]
  );

  const togglePlayback = useCallback(() => {
    if (!isPlaying && activeChapterDuration !== undefined && timeSecRef.current >= activeChapterDuration) {
      setCurrentTimeSec(0);
    }
    setIsPlaying(!isPlaying);
  }, [isPlaying, activeChapterDuration]);

  const skipBy = useCallback(
    (delta: number) => {
      const maxDur = activeChapter?.durationSec ?? 360;
      const maxPlayable =
        activeChapter?.status === 'generating'
          ? Math.max(1, Math.floor(maxDur * ((activeChapter.genPercent ?? 72) / 100)))
          : maxDur - 1;
      setCurrentTimeSec((prev) => Math.max(0, Math.min(maxPlayable, prev + delta)));
    },
    [activeChapter]
  );

  const changeChapter = useCallback(
    (chapterIndex: number, autoPlay = false) => {
      setBooks((prev) =>
        prev.map((b) => {
          if (b.id !== playingBook.id) return b;
          const found = b.chapters.find((c) => c.index === chapterIndex);
          if (!found) return b;
          return { ...b, currentChapterIndex: found.index, currentChapterTitle: found.title };
        })
      );
      setCurrentTimeSec(0);
      if (autoPlay) setIsPlaying(true);
    },
    [playingBook.id]
  );

  const updateReadingProgress = useCallback(
    (bookId: string, chapterIndex: number, chapterTitle: string, readPercent: number) => {
      setBooks((prev) =>
        prev.map((b) => {
          if (b.id !== bookId) return b;
          if (
            b.currentChapterIndex === chapterIndex &&
            b.currentChapterTitle === chapterTitle &&
            b.readPercent === readPercent
          ) {
            return b;
          }
          return {
            ...b,
            currentChapterIndex: chapterIndex,
            currentChapterTitle: chapterTitle,
            readPercent,
          };
        })
      );
    },
    []
  );

  const dismissRecovery = useCallback((bookId: string) => {
    setDismissedRecoveryIds((prev) => (prev.includes(bookId) ? prev : [...prev, bookId]));
  }, []);

  const resumeBookJob = useCallback(
    (bookId: string) => {
      const target = booksRef.current.find((b) => b.id === bookId);
      const summary = target ? getBookSynthesisSummary(target) : null;
      if (!target || !summary) return;
      setDismissedRecoveryIds((prev) => prev.filter((id) => id !== bookId));
      setBooks((prev) =>
        prev.map((book) =>
          book.id === bookId
            ? {
                ...enqueueChapters(book, getChapterScope(book, summary.range.end, summary.range.start)),
                lastCastRange: summary.range,
              }
            : book
        )
      );
      showToast('已继续合成');
    },
    [showToast]
  );

  const toggleLockCast = useCallback(
    (bookId: string, charId: string) => {
      const targetChar = booksRef.current
        .find((b) => b.id === bookId)
        ?.cast.find((c) => c.id === charId);
      if (!targetChar) return;
      const nextLocked = !targetChar.locked;
      setBooks((prev) =>
        prev.map((b) =>
          b.id !== bookId
            ? b
            : {
                ...b,
                cast: b.cast.map((c) => (c.id === charId ? { ...c, locked: nextLocked } : c)),
              }
        )
      );
      showToast(
        nextLocked ? `已锁定「${targetChar.name}」跨章声线` : `已解锁「${targetChar.name}」声线`
      );
    },
    [showToast]
  );

  const swapCharacterVoice = useCallback(
    (bookId: string, charId: string, voiceId: string) => {
      const targetChar = booksRef.current
        .find((b) => b.id === bookId)
        ?.cast.find((c) => c.id === charId);
      const alt = targetChar?.alternatives.find((a) => a.id === voiceId);
      if (!targetChar || !alt) return;
      setBooks((prev) =>
        prev.map((b) =>
          b.id !== bookId
            ? b
            : {
                ...b,
                cast: b.cast.map((c) => (c.id === charId ? withVoice(c, alt) : c)),
              }
        )
      );
      showToast(`「${targetChar.name}」已换为 ${alt.name}`);
    },
    [showToast]
  );

  const retryChapter = useCallback(
    (bookId: string, chapterIndex: number) => {
      const chapter = booksRef.current
        .find((b) => b.id === bookId)
        ?.chapters.find((c) => c.index === chapterIndex && c.status === 'failed');
      if (!chapter) return;
      setBooks((prev) =>
        prev.map((book) => (book.id === bookId ? enqueueChapters(book, [chapter], chapterIndex) : book))
      );
      showToast(`第 ${chapterIndex} 章已重新加入合成队列`);
    },
    [showToast]
  );

  const startCastJob = useCallback(
    (
      bookId: string,
      range: ChapterRange,
      plannedCast: BookItem['cast'],
      onJumpToPlayer: (id: string) => void
    ) => {
      const target = booksRef.current.find((b) => b.id === bookId);
      if (!target || range.end > target.totalChapters) return;

      const scope = getChapterScope(target, range.end, range.start);
      const preferredIndex =
        scope.find((c) => c.index === target.currentChapterIndex)?.index ?? scope[0]?.index;
      if (preferredIndex === undefined) return;
      const planned = enqueueChapters(target, scope, preferredIndex);
      const playable = planned.chapters.filter(
        (c) =>
          c.index >= range.start &&
          c.index <= range.end &&
          (c.status === 'ready' || c.status === 'generating')
      );
      const playback =
        playable.find((c) => c.index === preferredIndex) ??
        playable.find((c) => c.status === 'generating') ??
        playable[0];
      if (!playback) return;

      setDismissedRecoveryIds((prev) => prev.filter((id) => id !== bookId));
      setBooks((prev) =>
        prev.map((b) => {
          if (b.id !== bookId) return b;
          const requested = getChapterScope(b, range.end, range.start);
          const hasUnqueued = requested.some(
            (chapter) =>
              chapter.status !== 'ready' &&
              chapter.status !== 'generating' &&
              !chapter.generationScheduled
          );
          const next = {
            ...enqueueChapters(b, requested, preferredIndex),
            lastCastRange: hasUnqueued ? range : b.lastCastRange,
            currentChapterIndex: playback.index,
            currentChapterTitle: playback.title,
          };
          if (b.hasMultiVoice) return next;

          const generatedCues = buildGeneratedCues(b, playback);
          return {
            ...next,
            hasMultiVoice: true,
            cast: plannedCast.length ? plannedCast : getBookCast(b),
            chapters: next.chapters.map((chapter) =>
              chapter.index === playback.index ? { ...chapter, cues: generatedCues } : chapter
            ),
          };
        })
      );

      const missing = scope.filter(
        (c) => c.status !== 'ready' && c.status !== 'generating' && !c.generationScheduled
      ).length;
      onJumpToPlayer(bookId);
      if (target.currentChapterIndex !== playback.index || !target.hasMultiVoice) {
        setCurrentTimeSec(0);
      }
      if (missing > 0) showToast(`${missing} 章已加入合成队列`);
    },
    [showToast]
  );

  const importLocalBook = useCallback(
    async (file: File): Promise<BookItem | null> => {
      try {
        const book = await readLocalBook(file);
        setBooks((current) => [...current, book]);
        setActiveBookId(book.id);
        showToast(`已导入《${book.title}》`);
        return book;
      } catch (error) {
        showToast(
          error instanceof Error && /TXT/.test(error.message) ? error.message : '无法读取这份 TXT'
        );
        return null;
      }
    },
    [showToast]
  );

  return {
    books,
    booksRef,
    activeBookId,
    setActiveBookId,
    playingBookId,
    setPlayingBookId,
    activeBook,
    playingBook,
    activeChapter,
    activeCue,
    currentSpeaker,
    progressRatio,
    isPlaying,
    setIsPlaying,
    currentTimeSec,
    setCurrentTimeSec,
    speed,
    setSpeed,
    sleepTimer,
    setSleepTimer,
    dismissedRecoveryIds,
    selectBook,
    togglePlayback,
    skipBy,
    changeChapter,
    updateReadingProgress,
    dismissRecovery,
    resumeBookJob,
    toggleLockCast,
    swapCharacterVoice,
    retryChapter,
    startCastJob,
    importLocalBook,
  };
}
