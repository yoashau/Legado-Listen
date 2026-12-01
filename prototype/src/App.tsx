import { useCallback, useEffect, useRef, useState } from 'react';
import {
  VIEWPORTS,
  type BookItem,
  type ChapterRange,
  type ColorMode,
  type PrimaryTab,
  type ViewportId,
} from './data/mockData';
import { BookshelfScreen } from './components/BookshelfScreen';
import { BottomNavigation } from './components/BottomNavigation';
import { BookSourcesPanel } from './components/BookSourcesPanel';
import { AudiobookTasksPanel, BookDetailsPanel, LibraryDataPanel } from './components/LibraryManagement';
import { AgentSheet, type AgentSheetMode } from './components/AgentSheet';
import { PlayerScreen, type PlayerDrawer } from './components/PlayerScreen';
import { LiquidGlassDefs } from './components/LiquidGlassDefs';
import { ReaderScreen } from './components/ReaderScreen';
import type { ReaderDrawer } from './components/ReaderSubSheets';
import { WorkbenchPanel } from './components/WorkbenchPanel';
import { useAudiobookState } from './components/useAudiobookState';
import { makeBackup, mergeUnique, readLibraryBackup } from './data/libraryBackup';
import type { BookSource } from './data/bookSources';
import type { AgentOperation, AgentSession } from './data/agentOperations';
import {
  applyPreferenceOperation, DEFAULT_AGENT_PREFERENCES, describePreferenceChanges, restoreAgentPreferences,
  type AgentPreferences, type AgentUndo, type VoiceChange,
} from './data/agentPreference';
import { getBookSynthesisSummary } from './data/chapterQueue';
import type { AgentTool } from './data/agentIntent';
import { getAISettings, type AISettings } from './data/services';
import { useToast } from './components/useToast';
import { readPreference, saveDownload, usePreference, writePreference } from './data/storage';
import {
  DEFAULT_READER_SETTINGS,
  PAPER_THEMES,
  getChapterParagraphs,
  getInitialReaderBookmarks,
  getInitialReaderHighlights,
  type PaperThemeId,
  type ReaderBookmark,
  type ReaderHighlight,
  type ReaderSettings,
} from './data/readerContent';

function getInitialParam<T extends string>(key: string, allowed: readonly T[], fallback: T): T {
  const val = new URLSearchParams(window.location.search).get(key) as T | null;
  return val && allowed.includes(val) ? val : fallback;
}

export default function App() {
  const [pixelRatio, setPixelRatio] = useState(() => window.devicePixelRatio);
  useEffect(() => {
    const resolution = window.matchMedia(`(resolution: ${pixelRatio}dppx)`);
    const update = () => setPixelRatio(window.devicePixelRatio);
    resolution.addEventListener('change', update);
    return () => resolution.removeEventListener('change', update);
  }, [pixelRatio]);

  const [viewport, setViewport] = useState<ViewportId>(() =>
    getInitialParam('vp', ['393x852', '360x800', '412x915'] as const, '393x852')
  );
  const [colorMode, setColorMode] = usePreference<ColorMode>('color-mode', () =>
    getInitialParam('mode', ['light', 'dark'] as const, readPreference('color-mode', 'light'))
  );
  const [bookSources, setBookSources] = usePreference<BookSource[]>('book-sources', () => readPreference('book-sources', []));
  const [gutenberg, setGutenberg] = usePreference('gutenberg-source', () => readPreference('gutenberg-source', true));
  const [activeTab, setActiveTab] = useState<PrimaryTab>(() =>
    getInitialParam('tab', ['bookshelf', 'discover', 'listen'] as const, 'bookshelf')
  );
  const [playerOpen, setPlayerOpen] = useState<boolean>(() =>
    new URLSearchParams(window.location.search).get('view') === 'player'
  );
  const [agentMode, setAgentMode] = useState<AgentSheetMode>(() =>
    getInitialParam('agent', ['closed', 'half', 'full'] as const, 'closed')
  );
  const agentBackRef = useRef<(() => boolean) | null>(null);
  const playerBackRef = useRef<(() => boolean) | null>(null);
  const readerBackRef = useRef<(() => boolean) | null>(null);
  const initialReaderHud = useRef<boolean>(
    new URLSearchParams(window.location.search).get('readerHud') === '1'
  );
  const initialReaderDrawer = useRef<ReaderDrawer>(
    getInitialParam('readerDrawer', ['none', 'toc', 'typography', 'search'] as const, 'none')
  );
  const initialAutoScroll = useRef<boolean>(
    new URLSearchParams(window.location.search).get('autoscroll') === '1'
  );
  const [orbMenuOpen, setOrbMenuOpen] = useState<boolean>(() => {
    if (playerOpen || agentMode !== 'closed') return false;
    return new URLSearchParams(window.location.search).get('orbmenu') === '1';
  });
  const [emptyMode, setEmptyMode] = useState<boolean>(() =>
    new URLSearchParams(window.location.search).get('empty') === '1'
  );
  const [miniCollapsed, setMiniCollapsed] = useState<boolean>(() =>
    new URLSearchParams(window.location.search).get('folded') === '1'
  );
  const [panelCollapsed, setPanelCollapsed] = useState<boolean>(() =>
    window.matchMedia('(max-width: 840px)').matches
  );

  useEffect(() => {
    const mq = window.matchMedia('(max-width: 840px)');
    const onChange = (e: MediaQueryListEvent) => setPanelCollapsed(e.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);

  const [aiSettings, setAISettings] = useState<AISettings | null>(null);
  const [pendingTool, setPendingTool] = useState<AgentTool | null>(null);
  useEffect(() => {
    const controller = new AbortController();
    void getAISettings(controller.signal).then(setAISettings).catch(() => {});
    return () => controller.abort();
  }, []);

  const handleOpenTool = useCallback((tool: AgentTool) => {
    setOrbMenuOpen(false);
    setPendingTool(tool);
    setAgentMode((current) => current === 'closed' ? 'half' : current);
  }, []);
  const handleClearPendingTool = useCallback(() => setPendingTool(null), []);

  const [pendingPrompt, setPendingPrompt] = useState<string | null>(null);
  const [pendingInputPrefill, setPendingInputPrefill] = useState<string | null>(null);
  const [playerDrawer, setPlayerDrawer] = useState<PlayerDrawer>(() =>
    playerOpen
      ? getInitialParam('drawer', ['none', 'cast', 'queue', 'speed', 'timer'] as const, 'none')
      : 'none'
  );

  const { toast, showToast } = useToast();
  const audio = useAudiobookState({ emptyMode, showToast });
  const {
    booksRef,
    activeBookId,
    setActiveBookId,
    openPlayback,
    importLocalBook,
    startCastJob,
    updateReadingProgress,
  } = audio;

  const [readerBookId, setReaderBookId] = useState<string | null>(() => {
    const view = new URLSearchParams(window.location.search).get('view');
    return view === 'reader' ? audio.activeBookId : null;
  });
  const [playerReturnBookId, setPlayerReturnBookId] = useState<string | null>(null);
  const [initialScroll] = useState(() => readPreference<Record<string, number>>('reader-scroll', {}));
  const readerScrollPositionsRef = useRef(initialScroll);
  const readerBook = readerBookId ? audio.books.find((b) => b.id === readerBookId) ?? null : null;

  const [readerSettings, setReaderSettings] = usePreference<ReaderSettings>('reader-settings', () => {
    const saved = { ...DEFAULT_READER_SETTINGS, ...readPreference<Partial<ReaderSettings>>('reader-settings', {}) };
    const paperParam = new URLSearchParams(window.location.search).get('paper') as PaperThemeId | null;
    const matchedPaper = PAPER_THEMES.find((p) => p.id === paperParam);
    if (!matchedPaper) return saved;
    return matchedPaper.tone === 'dark'
      ? { ...saved, darkPaper: matchedPaper.id }
      : { ...saved, lightPaper: matchedPaper.id };
  });
  const [readerBookmarks, setReaderBookmarks] = usePreference<ReaderBookmark[]>('bookmarks', () =>
    readPreference('bookmarks', getInitialReaderBookmarks(audio.books))
  );
  const [readerHighlights, setReaderHighlights] = usePreference<ReaderHighlight[]>('highlights', () =>
    readPreference('highlights', getInitialReaderHighlights(audio.books))
  );

  const handleUpdateReaderSettings = useCallback((patch: Partial<ReaderSettings>) => {
    setReaderSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const handleResetReaderTypography = useCallback(() => {
    setReaderSettings((prev) => ({
      ...prev,
      fontSize: DEFAULT_READER_SETTINGS.fontSize,
      lineHeight: DEFAULT_READER_SETTINGS.lineHeight,
      fontFamily: DEFAULT_READER_SETTINGS.fontFamily,
      margin: DEFAULT_READER_SETTINGS.margin,
      indent: DEFAULT_READER_SETTINGS.indent,
      brightness: DEFAULT_READER_SETTINGS.brightness,
    }));
    showToast('已恢复默认阅读排版');
  }, [showToast]);

  const handleToggleReaderBookmark = useCallback(
    (entry: Omit<ReaderBookmark, 'id' | 'createdAt'>, desired?: boolean) => {
      setReaderBookmarks((prev) => {
        const existing = prev.find(
          (b) => b.bookId === entry.bookId && b.chapterIndex === entry.chapterIndex
        );
        const shouldAdd = desired ?? !existing;
        if (!shouldAdd) {
          if (!existing) return prev;
          showToast('已取消本章书签');
          return prev.filter((b) => b.id !== existing.id);
        }
        if (existing) return prev;
        showToast('已添加书签');
        return [
          {
            ...entry,
            id: `bm-${Date.now()}`,
            createdAt: '刚刚',
          },
          ...prev,
        ];
      });
    },
    [showToast]
  );

  const handleRemoveReaderBookmark = useCallback(
    (id: string) => {
      setReaderBookmarks((prev) => prev.filter((b) => b.id !== id));
      showToast('已删除书签');
    },
    [showToast]
  );

  const handleToggleReaderHighlight = useCallback(
    (entry: Omit<ReaderHighlight, 'id' | 'createdAt'>) => {
      setReaderHighlights((prev) => {
        const existing = prev.find((h) => {
          if (h.bookId !== entry.bookId || h.chapterIndex !== entry.chapterIndex || h.paragraphIndex !== entry.paragraphIndex) {
            return false;
          }
          if (
            h.startOffset !== undefined &&
            h.endOffset !== undefined &&
            entry.startOffset !== undefined &&
            entry.endOffset !== undefined
          ) {
            return h.startOffset < entry.endOffset && entry.startOffset < h.endOffset;
          }
          return true;
        });
        if (existing) {
          showToast('已取消划线');
          return prev.filter((h) => h.id !== existing.id);
        }
        showToast('已划线');
        return [
          {
            ...entry,
            id: `hl-${Date.now()}`,
            createdAt: '刚刚',
          },
          ...prev,
        ];
      });
    },
    [showToast]
  );

  const handleRemoveReaderHighlight = useCallback(
    (id: string) => {
      setReaderHighlights((prev) => prev.filter((h) => h.id !== id));
      showToast('已删除划线');
    },
    [showToast]
  );

  const vpSpec = VIEWPORTS.find((v) => v.id === viewport) ?? VIEWPORTS[0];

  useEffect(() => {
    if (!playerOpen) setPlayerDrawer('none');
  }, [playerOpen]);

  useEffect(() => {
    if (playerOpen || agentMode !== 'closed' || readerBookId) {
      setOrbMenuOpen(false);
    }
  }, [playerOpen, agentMode, readerBookId]);

  useEffect(() => {
    if (agentMode !== 'closed') setPlayerDrawer('none');
  }, [agentMode]);

  const handleClosePlayer = useCallback(() => {
    setPlayerOpen(false);
    if (playerReturnBookId) {
      setReaderBookId(playerReturnBookId);
      setPlayerReturnBookId(null);
      return;
    }
    setMiniCollapsed(false);
  }, [playerReturnBookId]);

  const handleAndroidBack = useCallback(
    (fromButton = false) => {
      if (orbMenuOpen) {
        setOrbMenuOpen(false);
        return;
      }
      if (agentMode !== 'closed') {
        if (agentBackRef.current?.()) return;
        setAgentMode(agentMode === 'full' ? 'half' : 'closed');
        return;
      }
      if (playerOpen && playerDrawer !== 'none') {
        if (playerBackRef.current?.()) return;
        setPlayerDrawer('none');
        return;
      }
      if (readerBookId) {
        if (readerBackRef.current?.()) return;
        setReaderBookId(null);
        return;
      }
      if (playerOpen) {
        handleClosePlayer();
        return;
      }
      if (activeTab !== 'bookshelf') {
        setActiveTab('bookshelf');
        return;
      }
      if (emptyMode) {
        setEmptyMode(false);
        return;
      }
      if (fromButton) {
        showToast('已在书架首页（返回栈已清空）');
      }
    },
    [orbMenuOpen, agentMode, playerOpen, playerDrawer, readerBookId, handleClosePlayer, activeTab, emptyMode, showToast]
  );

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !e.isComposing) {
        e.preventDefault();
        e.stopPropagation();
        e.stopImmediatePropagation();
        handleAndroidBack(false);
      }
    };
    window.addEventListener('keydown', onKeyDown, true);
    return () => window.removeEventListener('keydown', onKeyDown, true);
  }, [handleAndroidBack]);

  const handleJumpToPlayer = useCallback((bookId: string, chapterIndex?: number) => {
    setEmptyMode(false);
    setOrbMenuOpen(false);
    setPlayerReturnBookId(readerBookId);
    setReaderBookId(null);
    setAgentMode('closed');
    setMiniCollapsed(false);
    setPlayerOpen(true);
    openPlayback(bookId, chapterIndex);
  }, [readerBookId, openPlayback]);

  const handleContinueListening = useCallback((bookId?: string, chapterIndex?: number) => {
    const targetId = bookId ?? activeBookId;
    const target = booksRef.current.find((book) => book.id === targetId);
    if (!target) return;
    const chapter = target.chapters.find((item) => item.index === (chapterIndex ?? target.listeningChapterIndex))
      ?? target.chapters.find((item) => item.audioKey || item.generationScheduled);
    if (chapter?.audioKey || chapter?.generationScheduled) {
      handleJumpToPlayer(targetId, chapter.index);
      return;
    }
    setActiveBookId(targetId);
    setOrbMenuOpen(false);
    setPendingPrompt(`把《${target.title}》${chapterIndex ? `第 ${chapterIndex} 章` : ''}做成多人有声书`);
    setAgentMode('half');
  }, [activeBookId, booksRef, setActiveBookId, handleJumpToPlayer]);

  const handleContinueReading = useCallback(
    (id: string, chapterIndex?: number) => {
      const list = booksRef.current;
      const b = list.find((x) => x.id === id) ?? list.find((x) => x.id === activeBookId) ?? list[0];
      if (!b) return;
      setEmptyMode(false);
      setOrbMenuOpen(false);
      setPlayerOpen(false);
      setPlayerReturnBookId(null);
      setAgentMode('closed');
      setActiveBookId(b.id);
      if (chapterIndex !== undefined) {
        const chapter = b.chapters.find((entry) => entry.index === chapterIndex);
        if (chapter) updateReadingProgress(b.id, chapter.index, chapter.title, Math.floor((chapter.index - 1) / b.totalChapters * 100));
      }
      setReaderBookId(b.id);
    },
    [activeBookId, booksRef, setActiveBookId, updateReadingProgress]
  );

  const handleOpenBookProgress = useCallback(
    (bookId: string, running: boolean) => {
      const target = booksRef.current.find((b) => b.id === bookId);
      if (!target) return;
      setOrbMenuOpen(false);
      setPendingPrompt(running ? `《${target.title}》合成进度` : `继续合成《${target.title}》`);
      setAgentMode('half');
    },
    [booksRef]
  );

  const handleOpenAgentWithIntent = useCallback((intent?: string) => {
    setOrbMenuOpen(false);
    if (intent) setPendingPrompt(intent);
    setAgentMode('half');
  }, []);

  const handleOpenAgentSearch = useCallback((query?: string) => {
    const cleaned = (query ?? '').trim();
    setOrbMenuOpen(false);
    setReaderBookId(null);
    if (cleaned) setPendingPrompt(`/search ${cleaned}`);
    else setPendingInputPrefill('');
    setAgentMode('half');
  }, []);

  const handleExitEmptyMode = useCallback(() => {
    audio.loadExamples();
    setEmptyMode(false);
    showToast('已载入示例藏书');
  }, [audio.loadExamples, showToast]);

  const handleImportLocalBook = useCallback(
    async (file: File) => {
      const imported = await importLocalBook(file);
      if (imported) {
        setEmptyMode(false);
        setActiveTab('bookshelf');
      }
    },
    [importLocalBook]
  );

  const handleStartCastJob = useCallback(
    (bookId: string, range: ChapterRange, plannedCast: BookItem['cast']) => {
      startCastJob(bookId, range, plannedCast, handleJumpToPlayer);
    },
    [startCastJob, handleJumpToPlayer]
  );

  const [agentUndo, setAgentUndo] = usePreference<AgentUndo | null>('agent-undo', () => readPreference('agent-undo', null));
  const session: AgentSession = {
    mode: colorMode,
    reader: readerSettings,
    speed: audio.speed,
    timer: audio.sleepTimer,
    playing: audio.isPlaying,
    playingBookId: audio.playingBook.id,
  };

  const setPreferences = (before: AgentPreferences, after: AgentPreferences) => {
    if (before.mode !== after.mode) setColorMode(after.mode);
    if (before.reader !== after.reader) setReaderSettings(after.reader);
    if (before.speed !== after.speed) audio.setSpeed(after.speed);
    if (before.timer !== after.timer) audio.setSleepTimer(after.timer);
  };

  const restoreLastAgentChange = (current: AgentPreferences) => {
    if (!agentUndo) return { preferences: current, text: '还没有可以撤销的 AI 设置' };
    const restored = restoreAgentPreferences(current, agentUndo);
    const changed = describePreferenceChanges(current, restored).length > 0;
    let restoredVoices = false;
    for (const change of agentUndo.voices) {
      const role = booksRef.current.find((book) => book.id === change.bookId)?.cast.find((entry) => entry.id === change.roleId);
      if (!role) continue;
      const voiceId = role.voiceId === change.after.voiceId ? change.before.voiceId : undefined;
      const locked = role.locked === change.after.locked ? change.before.locked : undefined;
      if ((voiceId && voiceId !== role.voiceId) || (locked !== undefined && locked !== role.locked)) {
        audio.updateVoice(change.bookId, change.roleId, voiceId, locked);
        restoredVoices = true;
      }
    }
    setAgentUndo(null);
    return { preferences: restored, text: changed || restoredVoices ? '已撤销上一次 AI 设置' : '相关设置已由你另外调整' };
  };

  const executeAgentOperations = (operations: AgentOperation[]) => {
    const original = { mode: session.mode, reader: session.reader, speed: session.speed, timer: session.timer };
    const undone = operations.some((operation) => operation.type === 'undo') ? restoreLastAgentChange(original) : undefined;
    const before = undone?.preferences ?? original;
    let next = before;
    const voiceChanges = new Map<string, VoiceChange>();
    const bookmarkStates = new Map<string, boolean>();
    const receipts = undone ? [undone.text] : [];
    let entry: Extract<AgentOperation, { type: 'open' }> | undefined;
    let reset = false;
    for (const operation of operations) {
      switch (operation.type) {
        case 'theme':
        case 'reader':
        case 'speed':
        case 'timer':
          next = applyPreferenceOperation(next, operation);
          break;
        case 'reset':
          next = DEFAULT_AGENT_PREFERENCES;
          reset = true;
          break;
        case 'undo':
          break;
        case 'playback':
          receipts.push(audio.controlPlayback(operation.action, operation.seconds));
          break;
        case 'open':
          entry ??= operation;
          break;
        default: {
          const book = booksRef.current.find((item) => item.id === operation.bookId);
          if (!book) {
            receipts.push('这本书已不在书架中');
            break;
          }
          if (operation.type === 'task') {
            const summary = getBookSynthesisSummary(book);
            if (operation.action === 'pause' && summary?.running) {
              audio.pauseBookJob(book.id);
              receipts.push(`已暂停《${book.title}》的配音`);
            } else if (operation.action === 'resume' && summary && !summary.running && summary.remaining) {
              audio.resumeBookJob(book.id);
              receipts.push(`已继续《${book.title}》的配音`);
            } else receipts.push('这本书当前没有可切换状态的配音任务');
          } else if (operation.type === 'bookmark') {
            const target = book.chapters.find((chapter) => chapter.index === (operation.chapter ?? book.currentChapterIndex));
            if (!target) {
              receipts.push('找不到需要标记的章节');
              break;
            }
            const key = book.id + ':' + target.index;
            const existing = bookmarkStates.get(key) ?? readerBookmarks.some((bookmark) => bookmark.bookId === book.id && bookmark.chapterIndex === target.index);
            if (operation.add === existing) {
              receipts.push(operation.add ? '这一章已有书签' : '这一章没有书签');
              break;
            }
            const excerpt = getChapterParagraphs(book, target)[0]?.slice(0, 100) || target.title;
            handleToggleReaderBookmark({
              bookId: book.id, chapterIndex: target.index, chapterTitle: target.title, paragraphIndex: 0,
              excerpt, scrollRatio: readerScrollPositionsRef.current[key] ?? 0,
            }, operation.add);
            bookmarkStates.set(key, operation.add);
            receipts.push(`已${operation.add ? '为' : '取消'}「${target.title}」${operation.add ? '添加' : '的'}书签`);
          } else if (operation.type === 'read') {
            if (operation.chapter && !book.chapters.some((chapter) => chapter.index === operation.chapter && getChapterParagraphs(book, chapter).length)) {
              receipts.push(`第 ${operation.chapter} 章暂无可读正文`);
              break;
            }
            handleContinueReading(book.id, operation.chapter);
          } else if (operation.type === 'listen') {
            const chapter = book.chapters.find((item) => item.index === (operation.chapter ?? book.listeningChapterIndex))
              ?? (operation.chapter === undefined ? book.chapters.find((item) => item.audioKey) : undefined);
            if (chapter?.audioKey) handleJumpToPlayer(book.id, chapter.index);
            else entry ??= { type: 'open', label: '查看配音方案', tool: { view: 'cast', bookId: book.id, chapterIndex: operation.chapter } };
          } else if (operation.type === 'voice') {
            const role = book.cast.find((item) => item.id === operation.roleId);
            if (!role) {
              receipts.push('这本书没有对应的角色');
              break;
            }
            const voice = role.alternatives.find((option) => option.id === operation.voiceId);
            const key = book.id + ':' + role.id;
            const prior = voiceChanges.get(key);
            const originalVoice = prior?.before ?? { voiceId: role.voiceId, locked: role.locked };
            const current = prior?.after ?? originalVoice;
            const updated = { voiceId: voice?.id ?? current.voiceId, locked: operation.locked ?? current.locked };
            if (current.voiceId === updated.voiceId && current.locked === updated.locked) {
              receipts.push(`「${role.name}」已经使用这项设置`);
              break;
            }
            audio.updateVoice(book.id, role.id, voice?.id, operation.locked);
            voiceChanges.set(key, { bookId: book.id, roleId: role.id, before: originalVoice, after: updated });
            if (voice) receipts.push(`「${role.name}」已选用${voice.name}，用于后续合成`);
            if (operation.locked !== undefined) receipts.push(`已${operation.locked ? '锁定' : '解锁'}「${role.name}」的声线`);
          }
        }
      }
    }
    const changes = describePreferenceChanges(before, next);
    setPreferences(original, next);
    if (changes.length || voiceChanges.size) {
      setAgentUndo({ before, after: next, voices: [...voiceChanges.values()] });
    }
    if (reset) receipts.push('已恢复默认外观、阅读排版、播放语速和定时设置');
    else if (changes.length) receipts.push('已应用 ' + changes.join('、'));
    if (entry) receipts.push(entry.label === '查看配音方案' ? '已打开配音方案，确认后开始生成' : '已' + entry.label);
    if (!receipts.length && next !== before) receipts.push('当前已使用这些设置');
    return { text: receipts.join('。'), action: entry ? { label: entry.label, tool: entry.tool } : undefined };
  };

  const exportLibrary = () => {
    const backup = makeBackup({
      books: audio.books, sources: bookSources, gutenberg, bookmarks: readerBookmarks, highlights: readerHighlights,
      settings: readerSettings, mode: colorMode, readingPositions: readerScrollPositionsRef.current, speed: audio.speed,
    });
    saveDownload(new Blob([JSON.stringify(backup)], { type: 'application/json' }), 'Legado-书架备份.json');
  };

  const restoreLibrary = async (file: File) => {
    const backup = await readLibraryBackup(file);
    audio.mergeBooks(backup.books);
    setBookSources((current) => mergeUnique(current, backup.sources));
    setGutenberg(backup.gutenberg);
    setReaderBookmarks((current) => mergeUnique(current, backup.bookmarks));
    setReaderHighlights((current) => mergeUnique(current, backup.highlights));
    readerScrollPositionsRef.current = { ...backup.readingPositions, ...readerScrollPositionsRef.current };
    writePreference('reader-scroll', readerScrollPositionsRef.current);
    setReaderSettings(backup.settings);
    setColorMode(backup.mode);
    audio.setSpeed(backup.speed);
    setEmptyMode(false);
  };

  const removeLibraryBook = (id: string) => {
    audio.removeBook(id);
    setReaderBookmarks((current) => current.filter((item) => item.bookId !== id));
    setReaderHighlights((current) => current.filter((item) => item.bookId !== id));
    for (const key of Object.keys(readerScrollPositionsRef.current)) {
      if (key.startsWith(id + ':')) delete readerScrollPositionsRef.current[key];
    }
    writePreference('reader-scroll', readerScrollPositionsRef.current);
    if (readerBookId === id) setReaderBookId(null);
    if (playerOpen && audio.playingBook.id === id) handleClosePlayer();
    setAgentMode('closed');
    showToast('已从书架移除');
  };

  const renderManagement = (tool: AgentTool, openTool: (next: AgentTool) => void) => {
    switch (tool.view) {
      case 'settings':
        return <LibraryDataPanel onExport={exportLibrary} onRestore={restoreLibrary} onClearAudio={audio.clearAudioCache}
          onOpenTool={openTool} onReset={() => showToast(executeAgentOperations([{ type: 'reset' }]).text)}
          canUndo={Boolean(agentUndo)} onUndo={() => showToast(executeAgentOperations([{ type: 'undo' }]).text)} />;
      case 'sources':
        return <BookSourcesPanel items={bookSources} gutenberg={gutenberg} onChangeGutenberg={setGutenberg} onChange={setBookSources} />;
      case 'tasks':
        return <AudiobookTasksPanel books={audio.books} progress={audio.jobProgress} onOpenTool={openTool} onPause={audio.pauseBookJob}
          onResume={audio.resumeBookJob} onCancel={audio.cancelBookJob} />;
      case 'book-details': {
        const book = audio.books.find((entry) => entry.id === tool.bookId);
        return book && <BookDetailsPanel key={book.id} book={book} onRead={handleContinueReading} onOpenTool={openTool}
          onRemove={removeLibraryBook} onError={showToast} />;
      }
      default:
        return null;
    }
  };

  const handleClearPendingPrompt = useCallback(() => setPendingPrompt(null), []);
  const handleClearPendingInputPrefill = useCallback(() => setPendingInputPrefill(null), []);
  const ambientTheme = (playerOpen ? audio.playingBook : audio.activeBook).coverTheme;

  return (
    <div className="workbench" data-mode={colorMode} style={{ '--device-pixel': `${1 / pixelRatio}px` }}>
      <LiquidGlassDefs />

      <WorkbenchPanel
        collapsed={panelCollapsed}
        onToggleCollapsed={() => setPanelCollapsed((v) => !v)}
        colorMode={colorMode}
        onChangeColorMode={setColorMode}
        viewport={viewport}
        onChangeViewport={setViewport}
        activeTab={activeTab}
        playerOpen={playerOpen}
        agentMode={agentMode}
        emptyMode={emptyMode}
        orbMenuOpen={orbMenuOpen}
        readerOpen={Boolean(readerBook)}
        onSelectMainTab={(tab) => {
          setReaderBookId(null);
          setPlayerReturnBookId(null);
          setPlayerOpen(false);
          setAgentMode('closed');
          setOrbMenuOpen(false);
          setEmptyMode(false);
          setActiveTab(tab);
        }}
        onOpenReader={() => {
          handleContinueReading(activeBookId);
        }}
        onOpenFullscreenPlayer={() => {
          setReaderBookId(null);
          setPlayerReturnBookId(null);
          setOrbMenuOpen(false);
          setAgentMode('closed');
          setEmptyMode(false);
          setPlayerDrawer('none');
          setPlayerOpen(true);
        }}
        onToggleEmptyMode={() => {
          setReaderBookId(null);
          setPlayerReturnBookId(null);
          setPlayerOpen(false);
          setAgentMode('closed');
          setOrbMenuOpen(false);
          if (activeTab === 'discover') {
            setActiveTab('bookshelf');
            setEmptyMode(true);
            return;
          }
          setEmptyMode((v) => !v);
        }}
        onToggleAgentMode={(target) => {
          setOrbMenuOpen(false);
          setPlayerDrawer('none');
          setAgentMode((m) => (m === target ? 'closed' : target));
        }}
        onToggleOrbMenu={() => {
          setReaderBookId(null);
          setPlayerReturnBookId(null);
          setPlayerOpen(false);
          setAgentMode('closed');
          setOrbMenuOpen((v) => !v);
        }}
        onAndroidBack={() => handleAndroidBack(true)}
      />

      <main
        className="device-stage"
        style={{ '--preview-width': `${vpSpec.width}px`, '--preview-height': `${vpSpec.height}px` }}
      >
        <div className="device-bezel">
          <div
            className="device-screen"
            data-testid="device-screen"
            data-view={playerOpen ? 'player' : undefined}
            data-mode={colorMode}
            data-viewport={viewport}
            style={{
              '--aura-primary': ambientTheme.auraPrimary,
              '--aura-secondary': ambientTheme.auraSecondary,
            }}
          >
            <div className="android-status-bar" aria-hidden="true">
              <span className="android-status-bar__time">21:40</span>
              <span className="android-status-bar__camera" />
              <span className="android-status-bar__icons">
                <span>5G</span>
                <span className="battery-pill">
                  <span className="battery-pill__fill" />
                </span>
              </span>
            </div>

            <div className="app-content-layer">
              <div
                className="app-stage-root"
                inert={agentMode !== 'closed' || Boolean(readerBook)}
              >
                {!playerOpen ? (
                  <>
                    <BookshelfScreen
                      activeTab={activeTab}
                      miniCollapsed={emptyMode || miniCollapsed}
                      books={audio.books}
                      activeBook={audio.activeBook}
                      playingBookId={audio.playingBook.id}
                      isPlaying={audio.isPlaying}
                      emptyMode={emptyMode}
                      needsAISetup={aiSettings?.source !== 'saved' && aiSettings?.source !== 'environment'}
                      onOpenTool={handleOpenTool}
                      gutenberg={gutenberg}
                      bookSources={bookSources}
                      dismissedRecoveryIds={audio.dismissedRecoveryIds}
                      onSelectBook={audio.selectBook}
                      onContinueListening={handleContinueListening}
                      onContinueReading={handleContinueReading}
                      onDismissRecovery={audio.dismissRecovery}
                      onOpenBookProgress={handleOpenBookProgress}
                      onOpenAgentWithIntent={handleOpenAgentWithIntent}
                      onOpenAgentSearch={handleOpenAgentSearch}
                      onExitEmptyMode={handleExitEmptyMode}
                      onImportLocalBook={handleImportLocalBook}
                    />

                    <BottomNavigation
                      activeTab={activeTab}
                      onSelectTab={setActiveTab}
                      onOpenAgent={() => {
                        setOrbMenuOpen(false);
                        setAgentMode('half');
                      }}
                      onOpenVoiceAgent={() => {
                        if (emptyMode) {
                          handleOpenAgentSearch('');
                          return;
                        }
                        handleOpenAgentWithIntent('调整声线');
                      }}
                      hasAudioSession={!emptyMode && audio.playingBook.hasMultiVoice}
                      activeBook={audio.playingBook}
                      currentSpeakerName={audio.currentSpeaker?.name}
                      isPlaying={audio.isPlaying}
                      progressRatio={audio.progressRatio}
                      miniCollapsed={miniCollapsed}
                      orbMenuOpen={orbMenuOpen}
                      onSetOrbMenuOpen={setOrbMenuOpen}
                      onTogglePlay={audio.togglePlayback}
                      onToggleMiniCollapsed={() => {
                        if (emptyMode) {
                          showToast('书架里还没有书');
                          return;
                        }
                        setMiniCollapsed((prev) => {
                          const next = !prev;
                          showToast(next ? '已收起听书浮条，长按助手可恢复' : '已恢复听书浮条');
                          return next;
                        });
                      }}
                      onOpenPlayer={() => {
                        setOrbMenuOpen(false);
                        setPlayerReturnBookId(null);
                        if (emptyMode) {
                          handleOpenAgentSearch('');
                          return;
                        }
                        setPlayerOpen(true);
                      }}
                    />
                  </>
                ) : (
                  <PlayerScreen
                    book={audio.playingBook}
                    currentChapter={audio.activeChapter}
                    activeCue={audio.activeCue}
                    isPlaying={audio.isPlaying}
                    currentTimeSec={audio.currentTimeSec}
                    waitingForAudio={audio.waitingForAudio}
                    speed={audio.speed}
                    sleepTimer={audio.sleepTimer}
                    drawer={playerDrawer}
                    backActionRef={playerBackRef}
                    returnToReader={Boolean(playerReturnBookId)}
                    onChangeDrawer={setPlayerDrawer}
                    onClose={handleClosePlayer}
                    onTogglePlay={audio.togglePlayback}
                    onSeek={audio.setCurrentTimeSec}
                    onSkip={audio.skipBy}
                    onChangeChapter={audio.changeChapter}
                    onChangeSpeed={audio.setSpeed}
                    onChangeSleepTimer={audio.setSleepTimer}
                    onOpenAgentTune={(prompt) => {
                      setPlayerDrawer('none');
                      setOrbMenuOpen(false);
                      if (prompt) setPendingPrompt(prompt);
                      setAgentMode('half');
                    }}
                    onToggleLockCast={audio.toggleLockCast}
                    onSwapCharacterVoice={audio.swapCharacterVoice}
                    onRetryChapter={audio.retryChapter}
                    onShowToast={showToast}
                  />
                )}
              </div>

              <ReaderScreen
                book={readerBook}
                inert={agentMode !== 'closed'}
                colorMode={colorMode}
                settings={readerSettings}
                bookmarks={readerBookmarks}
                highlights={readerHighlights}
                initialHudOpen={initialReaderHud.current}
                initialDrawer={initialReaderDrawer.current}
                initialAutoScroll={initialAutoScroll.current}
                savedScrollPositionsRef={readerScrollPositionsRef}
                backActionRef={readerBackRef}
                onClose={() => setReaderBookId(null)}
                onChangeColorMode={setColorMode}
                onChangeSettings={handleUpdateReaderSettings}
                onResetTypography={handleResetReaderTypography}
                onToggleBookmark={handleToggleReaderBookmark}
                onRemoveBookmark={handleRemoveReaderBookmark}
                onToggleHighlight={handleToggleReaderHighlight}
                onRemoveHighlight={handleRemoveReaderHighlight}
                onUpdateReadingProgress={updateReadingProgress}
                onStartListening={handleContinueListening}
                onOpenAiAssistant={handleOpenAgentWithIntent}
                onShowToast={showToast}
              />

              <AgentSheet
                mode={agentMode}
                onChangeMode={setAgentMode}
                backActionRef={agentBackRef}
                contextSource={readerBook ? 'reader' : playerOpen ? 'player' : 'bookshelf'}
                books={audio.books}
                hasBooks={!emptyMode && audio.books.length > 0}
                activeBook={readerBook ?? (playerOpen ? audio.playingBook : audio.activeBook)}
                activeSpeakerId={audio.currentSpeaker?.id}
                colorMode={colorMode}
                pendingPrompt={pendingPrompt}
                pendingTool={pendingTool}
                onClearPendingTool={handleClearPendingTool}
                aiSettings={aiSettings}
                session={session}
                onExecuteOperations={executeAgentOperations}
                onAISettings={setAISettings}
                renderManagement={renderManagement}
                gutenberg={gutenberg}
                bookSources={bookSources}
                onImportSource={async (entry, name) => {
                  const id = await audio.importSource(entry, name);
                  setEmptyMode(false);
                  return id;
                }}
                pendingInputPrefill={pendingInputPrefill}
                onClearPendingPrompt={handleClearPendingPrompt}
                onClearPendingInputPrefill={handleClearPendingInputPrefill}
                onResumeBookJob={audio.resumeBookJob}
                onStartCastJob={handleStartCastJob}
                onApplyPreference={setColorMode}
                onToggleLockCast={audio.toggleLockCast}
                onSwapCharacterVoice={audio.swapCharacterVoice}
                onJumpToPlayer={handleJumpToPlayer}
                onReadBook={handleContinueReading}
                onImportCatalog={audio.importCatalog}
                onSaveBookCast={audio.saveBookCast}
                onShowToast={showToast}
              />

              {toast && (
                <div
                  key={toast.id}
                  className={`app-toast lg-surface lg-live lg-lens lg-lens--dock ${toast.leaving ? 'is-leaving' : ''}`}
                  role="status"
                  aria-live="polite"
                >
                  <span>{toast.msg}</span>
                </div>
              )}
            </div>

            <div className="android-home-pill" aria-hidden="true" />
          </div>
        </div>
      </main>
    </div>
  );
}
