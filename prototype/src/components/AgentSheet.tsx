import { planAgentOperations, type AgentOperation, type AgentSession } from '../data/agentOperations';
import type { BookSource, SourceBook } from '../data/bookSources';
import { answerGreeting, answerReadingQuestion, isGreeting } from '../data/agentModel';
import { searchCatalog, type AISettings, type CatalogBook } from '../data/services';
import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import type { BookItem, ChapterRange, ColorMode } from '../data/mockData';
import { findActiveSynthesisBook } from '../data/chapterQueue';
import { AGENT_COMMANDS, getCastShortcut, getCommandTool, resolveAgentIntent, type AgentTool, type CommandView, type SearchMode } from '../data/agentIntent';
import { AISettingsPanel } from './AISettingsPanel';
import { AgentConversation, type AgentTurn } from './AgentConversation';
import { BookCastWorkspace, type CastDraft } from './BookCastWorkspace';
import { useAgentMotion } from './useAgentMotion';
import { animateSheetDismiss, useSheetDrag } from './useSheetDrag';
import { useVoiceAudition } from './useVoiceAudition';
import {
  BookCover,
  ChevronLeftIcon,
  ChevronRightIcon,
  CloseIcon,
  CollapseIcon,
  ExpandIcon,
  MoreIcon,
  SearchIcon,
  SendIcon,
} from './Icons';

export type AgentSheetMode = 'closed' | 'half' | 'full';
type ToolPage = { tool: AgentTool; scrollTop?: number };
interface AgentNavigation {
  pages: ToolPage[];
  enteredFromApp: boolean;
}

const conversation: AgentNavigation = { pages: [], enteredFromApp: false };
const toolTitles: Record<AgentTool['view'], string> = {
  cast: '配音',
  'cast-picker': '配音',
  'book-search': '找书',
  settings: '设置',
  sources: '书源',
  tasks: '配音任务',
  'book-details': '书籍详情',
};

const SEARCH_CMD_MATCH_RE = /^\s*\/search(?=\s|$)/i;
const SEARCH_CMD_STRIP_RE = /^\s*\/search\s*/i;

interface AgentSheetProps {
  mode: AgentSheetMode;
  onChangeMode: (mode: AgentSheetMode) => void;
  backActionRef: React.RefObject<(() => boolean) | null>;
  contextSource: 'bookshelf' | 'player' | 'reader';
  books: BookItem[];
  hasBooks: boolean;
  activeBook: BookItem;
  activeSpeakerId?: string;
  colorMode: ColorMode;
  pendingPrompt: string | null;
  pendingTool: AgentTool | null;
  onClearPendingTool: () => void;
  aiSettings: AISettings | null;
  session: AgentSession;
  onExecuteOperations: (operations: AgentOperation[]) => { text: string; action?: AgentTurn['action'] };
  onAISettings: (settings: AISettings) => void;
  renderManagement: (tool: AgentTool, openTool: (tool: AgentTool) => void) => React.ReactNode;
  pendingInputPrefill: string | null;
  onClearPendingPrompt: () => void;
  onClearPendingInputPrefill: () => void;
  onResumeBookJob: (bookId: string) => void;
  onStartCastJob: (bookId: string, range: ChapterRange, cast: BookItem['cast']) => void;
  onApplyPreference: (mode: ColorMode) => void;
  onToggleLockCast: (bookId: string, charId: string) => void;
  onSwapCharacterVoice: (bookId: string, charId: string, voiceId: string) => void;
  onJumpToPlayer: (bookId: string) => void;
  onReadBook: (bookId: string) => void;
  gutenberg: boolean;
  bookSources: BookSource[];
  onImportSource: (book: SourceBook, sourceName: string) => Promise<string>;
  onImportCatalog: (book: CatalogBook) => Promise<string>;
  onSaveBookCast: (bookId: string, cast: BookItem['cast']) => void;
  onShowToast: (message: string) => void;
}

function getColorModeLabel(mode: ColorMode): string {
  return mode === 'dark' ? '深色模式' : '浅色模式';
}

export const AgentSheet = React.memo<AgentSheetProps>(({
  mode,
  onChangeMode,
  backActionRef,
  contextSource,
  books,
  hasBooks,
  activeBook,
  activeSpeakerId,
  colorMode,
  pendingPrompt,
  pendingTool,
  onClearPendingTool,
  aiSettings,
  session,
  onExecuteOperations,
  onAISettings,
  renderManagement,
  pendingInputPrefill,
  onClearPendingPrompt,
  onClearPendingInputPrefill,
  onResumeBookJob,
  onStartCastJob,
  onApplyPreference,
  onToggleLockCast,
  onSwapCharacterVoice,
  onJumpToPlayer,
  onReadBook,
  gutenberg,
  bookSources,
  onImportSource,
  onImportCatalog,
  onSaveBookCast,
  onShowToast,
}) => {
  const [navigation, setNavigation] = useState<AgentNavigation>(conversation);
  const toolPage = navigation.pages.at(-1);
  const parentTool = navigation.pages.at(-2)?.tool;
  const activeFocalView = toolPage?.tool.view ?? 'conversation';
  const { stageRef, move, cancelMotion } = useAgentMotion(navigation, mode !== 'closed');
  const [turns, setTurns] = useState<AgentTurn[]>([]);
  const turnId = useRef(0);
  const answered = useRef<{ bookId?: string; prompt: string; reply: string }[]>([]);
  const pendingAnswers = useRef(new Map<AbortController, number>());
  const executeRef = useRef(onExecuteOperations);
  executeRef.current = onExecuteOperations;
  const [working, setWorking] = useState(false);
  const [addedCatalogId, setAddedCatalogId] = useState<string | null>(null);
  const [catalog, setCatalog] = useState<{ query: string; items: CatalogBook[]; error?: string }>({ query: '', items: [] });

  useEffect(() => () => {
    for (const controller of pendingAnswers.current.keys()) controller.abort();
  }, []);
  const [draft, setDraft] = useState('');
  const [commandMenuPinned, setCommandMenuPinned] = useState(false);
  const [commandMenuDismissed, setCommandMenuDismissed] = useState(false);
  const [selectedCommand, setSelectedCommand] = useState<number | null>(null);
  const [searchKeyword, setSearchKeyword] = useState<string>('');
  const [searchMode, setSearchMode] = useState<SearchMode>('direct');
  const [settingsTab, setSettingsTab] = useState<'ai' | 'preferences'>('ai');
  const [searchInput, setSearchInput] = useState('');
  const { auditioningId, triggerAudition, stopAudition } = useVoiceAudition(onShowToast);

  const sheetRef = useRef<HTMLElement>(null);
  const prevFocusRef = useRef<HTMLElement | null>(null);
  const bodyRef = useRef<HTMLDivElement>(null);
  const castDraftsRef = useRef<Record<string, CastDraft>>({});
  const inputRef = useRef<HTMLInputElement>(null);
  const commandButtonRef = useRef<HTMLButtonElement>(null);
  const backButtonRef = useRef<HTMLButtonElement>(null);
  const scrimRef = useRef<HTMLDivElement>(null);
  const closingRef = useRef<Animation | null>(null);
  const conversationScrollRef = useRef({ top: 0, follow: true });
  const conversationContextRef = useRef<{ activeBookId: string; toolBookId: string } | null>(null);
  const [hasScrollTop, setHasScrollTop] = useState(false);
  const [hasScrollMore, setHasScrollMore] = useState(false);

  const handleSaveCastDraft = useCallback((bookId: string, nextDraft: CastDraft) => {
    castDraftsRef.current[bookId] = nextDraft;
  }, []);

  const syncScrollHint = useCallback(() => {
    const el = bodyRef.current;
    if (el) {
      setHasScrollTop(el.scrollTop > 4);
      setHasScrollMore(el.scrollHeight - el.scrollTop - el.clientHeight > 4);
    }
  }, []);

  const castTool = toolPage?.tool.view === 'cast' ? toolPage.tool : null;
  const castBook = castTool ? books.find((book) => book.id === castTool.bookId) ?? activeBook : null;

  const inConversation = activeFocalView === 'conversation';
  const isDirectSearch = searchMode === 'direct';
  const inDirectSearch = activeFocalView === 'book-search' && isDirectSearch;
  const liveSearchTrimmed = (isDirectSearch ? searchInput.replace(SEARCH_CMD_STRIP_RE, '') : searchKeyword).trim();
  const catalogQuery = gutenberg && activeFocalView === 'book-search' && mode !== 'closed' ? liveSearchTrimmed : '';

  useEffect(() => {
    if (!catalogQuery) return;
    const controller = new AbortController();
    const timer = window.setTimeout(() => {
      void searchCatalog(catalogQuery, controller.signal).then((items) => {
        if (!controller.signal.aborted) setCatalog({ query: catalogQuery, items });
      }).catch((error) => {
        if (!controller.signal.aborted) {
          setCatalog({ query: catalogQuery, items: [], error: error instanceof Error ? error.message : '书目暂时不可用' });
        }
      });
    }, 300);
    return () => {
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [catalogQuery]);
  const commandPrefix = /^[\/／]([^\s/／]*)$/.exec(draft.trimStart())?.[1]?.toLowerCase();
  const castShortcut = getCastShortcut(commandPrefix);
  const menuCommands = AGENT_COMMANDS.filter(({ view, label, alias }) =>
    commandPrefix === undefined || label.startsWith(commandPrefix) || alias.startsWith(commandPrefix)
    || (view === 'cast' && castShortcut !== undefined)
    || (view === 'settings' && ['外观', 'appearance'].some((term) => term.startsWith(commandPrefix)))
  );
  const commandMenuOpen = inConversation && (commandMenuPinned || (commandPrefix !== undefined && !commandMenuDismissed));
  const focusedCommand = selectedCommand === null ? undefined : menuCommands[selectedCommand];
  const commandToSubmit = focusedCommand ?? (menuCommands.length === 1 ? menuCommands[0] : undefined);

  const dismissCommandMenu = useCallback(() => {
    setCommandMenuPinned(false);
    setCommandMenuDismissed(true);
    setSelectedCommand(null);
  }, []);

  const configureTool = useCallback((tool: AgentTool) => {
    if (tool.view === 'settings') setSettingsTab(tool.section ?? 'ai');
    if (tool.view === 'book-search') {
      setSearchKeyword(tool.mode === 'ai' ? tool.query : '');
      setSearchMode(tool.mode);
      setSearchInput(tool.mode === 'direct' ? tool.query : '');
    }
  }, []);

  const openTool = useCallback((tool: AgentTool, entry: 'app' | 'inside' = 'inside') => {
    if (closingRef.current) return;
    dismissCommandMenu();
    stopAudition();
    const commit = () => {
      configureTool(tool);
      setNavigation((current) => {
        if (entry === 'app') return { pages: [{ tool }], enteredFromApp: true };
        const active = current.pages.at(-1);
        if (!active) return { pages: [{ tool }], enteredFromApp: false };
        if (tool.view === 'cast' && active.tool.view === 'cast-picker' && current.pages.at(-2)?.tool.view === 'cast') {
          return { ...current, pages: [...current.pages.slice(0, -2), { tool }] };
        }
        let parent = active.tool;
        if (parent.view === 'book-search' && parent.mode === 'direct') parent = { ...parent, query: searchInput };
        if (parent.view === 'settings') parent = { ...parent, section: settingsTab };
        const scrollTop = bodyRef.current?.scrollTop ?? 0;
        return { ...current, pages: [...current.pages.slice(0, -1), { tool: parent, scrollTop }, { tool }] };
      });
    };
    if (entry === 'app') {
      cancelMotion();
      commit();
    } else move(1, commit);
  }, [cancelMotion, configureTool, dismissCommandMenu, move, searchInput, settingsTab, stopAudition]);

  const dismissSheet = useCallback(() => {
    if (closingRef.current) return;
    dismissCommandMenu();
    stopAudition();
    cancelMotion();
    if (stageRef.current) stageRef.current.inert = true;
    closingRef.current = animateSheetDismiss(sheetRef.current, scrimRef.current, () => {
      closingRef.current = null;
      onChangeMode('closed');
    });
  }, [cancelMotion, dismissCommandMenu, onChangeMode, stageRef, stopAudition]);

  const sheetHandle = useSheetDrag(mode, sheetRef, scrimRef, onChangeMode, dismissSheet);

  const goBack = useCallback(() => {
    if (closingRef.current) return;
    if (navigation.pages.length === 1 && navigation.enteredFromApp) {
      dismissSheet();
      return;
    }
    stopAudition();
    move(-1, () => {
      if (parentTool) configureTool(parentTool);
      setNavigation({ ...navigation, pages: navigation.pages.slice(0, -1) });
    });
  }, [configureTool, dismissSheet, move, navigation, parentTool, stopAudition]);

  const openCommand = (view: CommandView) => {
    if (commandPrefix !== undefined) setDraft('');
    const target = hasBooks ? activeBook : undefined;
    const lastInterrupted = castShortcut === 'resume' && hasBooks ? findActiveSynthesisBook(books) : undefined;
    const speaker = castShortcut === 'voices' && contextSource === 'player' ? activeSpeakerId : undefined;
    if (view === 'settings' && commandPrefix && ['外观', 'appearance'].some((term) => term.startsWith(commandPrefix))) {
      openTool({ view: 'settings', section: 'preferences' });
      return;
    }
    openTool(getCommandTool(view, lastInterrupted ?? target, castShortcut, speaker));
  };

  const submitConversation = (rawText: string) => {
    const text = rawText.trim();
    if (!text || pendingAnswers.current.size) return;
    if (SEARCH_CMD_MATCH_RE.test(text)) {
      setDraft('');
      openTool({ view: 'book-search', mode: 'direct', query: text.replace(SEARCH_CMD_STRIP_RE, '').trim() });
      return;
    }
    const context = conversationContextRef.current;
    const previousBook = context?.activeBookId === activeBook.id ? books.find((book) => book.id === context.toolBookId) : undefined;
    const book = hasBooks ? previousBook ?? activeBook : undefined;
    const greeting = isGreeting(text);
    const isReadingQuestion = /总结|摘要|回忆前文|剧情|解释|出场人物|人物关系|梳理人物|前文设定/.test(text);
    const response = resolveAgentIntent(text, books, book);
    const tool = response.action?.tool;
    const id = ++turnId.current;
    setDraft('');
    dismissCommandMenu();
    conversationScrollRef.current.follow = true;

    const update = (reply: string, action?: AgentTurn['action']) => setTurns((current) => current.map((turn) =>
      turn.id === id ? { ...turn, reply, action } : turn));
    const restore = /^(?:(?:请|帮我|请帮我)\s*)?(?:恢复默认(?:配置|偏好|设置)?|撤销(?:上次|上一次|刚才的)(?:\s*AI)?\s*(?:设置|更改|操作)?)[。！!]?$/i.test(text);
    if (restore) {
      const result = executeRef.current([{ type: text.includes('恢复默认') ? 'reset' : 'undo' }]);
      setTurns((current) => [...current, { id, prompt: text, reply: result.text }]);
      return;
    }
    if (!isReadingQuestion && tool?.view === 'settings' && /openrouter|api|密钥|模型设置/i.test(text)) {
      setTurns((current) => [...current, { ...response, id, prompt: text }]);
      openTool(tool);
      return;
    }

    if (aiSettings?.source === 'none') {
      if (!isReadingQuestion && (tool || response.preference || response.readerFontDelta)) {
        if (tool && 'bookId' in tool) conversationContextRef.current = { activeBookId: activeBook.id, toolBookId: tool.bookId };
        const changes: AgentOperation[] = [];
        if (response.preference) changes.push({ type: 'theme', mode: response.preference });
        if (response.readerFontDelta) changes.push({ type: 'reader', settings: {}, fontDelta: response.readerFontDelta });
        const result = changes.length ? executeRef.current(changes) : null;
        setTurns((current) => [...current, { ...response, reply: result?.text || response.reply, id, prompt: text }]);
        return;
      }
      setTurns((current) => [...current, {
        id, prompt: text, reply: '先添加 OpenRouter API 密钥，就可以让 AI 回答阅读问题或代为操作。',
        action: { label: '打开设置', tool: { view: 'settings' } },
      }]);
      return;
    }

    const controller = new AbortController();
    pendingAnswers.current.set(controller, id);
    setWorking(true);
    const questionBook = contextSource === 'reader' && hasBooks ? activeBook : book;
    const recent = answered.current.filter((turn) => turn.bookId === questionBook?.id).slice(-3);
    setTurns((current) => [...current, { id, prompt: text, reply: isReadingQuestion ? '正在读取上下文…' : '正在理解你的请求…' }]);
    const run = async () => {
      if (greeting) {
        const reply = await answerGreeting(text, controller.signal);
        if (!controller.signal.aborted) update(reply);
        return;
      }
      if (isReadingQuestion) {
        const { reply } = await answerReadingQuestion(text, questionBook, recent, controller.signal);
        if (controller.signal.aborted) return;
        answered.current = [...answered.current.slice(-19), { bookId: questionBook?.id, prompt: text, reply }];
        update(reply);
        return;
      }
      const plan = await planAgentOperations(text, hasBooks ? books : [], book, session, recent.at(-1)?.prompt ?? '', controller.signal);
      if (controller.signal.aborted) return;
      const result = executeRef.current(plan.operations);
      const reply = [result.text || plan.reply, plan.rejected ? '有部分操作无法匹配到现有设置。' : ''].filter(Boolean).join(' ');
      answered.current = [...answered.current.slice(-19), { bookId: questionBook?.id, prompt: text, reply }];
      update(reply || '请告诉我你想调整什么。', result.action);
      const next = result.action?.tool;
      if (next) {
        if ('bookId' in next) conversationContextRef.current = { activeBookId: activeBook.id, toolBookId: next.bookId };
        openTool(next);
      }
    };
    void run().catch((error) => {
      if (!controller.signal.aborted) update(error instanceof Error ? error.message : '助手暂时不可用，请重试');
    }).finally(() => {
      pendingAnswers.current.delete(controller);
      setWorking(pendingAnswers.current.size > 0);
    });
  };

  useLayoutEffect(() => {
    if (mode === 'closed') return;
    backActionRef.current = () => {
      if (commandMenuOpen) {
        dismissCommandMenu();
        if (document.activeElement !== inputRef.current) commandButtonRef.current?.focus({ preventScroll: true });
        return true;
      }
      if (toolPage) {
        if (mode === 'full' && navigation.pages.length === 1 && navigation.enteredFromApp) {
          return false;
        }
        goBack();
        return true;
      }
      if (mode === 'half') {
        dismissSheet();
        return true;
      }
      return false;
    };
    return () => { backActionRef.current = null; };
  }, [mode, commandMenuOpen, toolPage, navigation, backActionRef, dismissCommandMenu, dismissSheet, goBack]);

  useEffect(() => {
    if (mode !== 'closed') return;
    if (pendingAnswers.current.size) {
      const pending = new Set(pendingAnswers.current.values());
      pendingAnswers.current.forEach((_id, controller) => controller.abort());
      pendingAnswers.current.clear();
      setWorking(false);
      setTurns((current) => current.map((turn) => pending.has(turn.id) ? { ...turn, reply: '已停止本次请求' } : turn));
    }
    closingRef.current?.cancel();
    closingRef.current = null;
    dismissCommandMenu();
    stopAudition();
    setNavigation(conversation);
  }, [mode, dismissCommandMenu, stopAudition]);

  useLayoutEffect(() => {
    if (mode !== 'closed' && pendingPrompt) {
      if (SEARCH_CMD_MATCH_RE.test(pendingPrompt)) {
        openTool({ view: 'book-search', mode: 'direct', query: pendingPrompt.replace(SEARCH_CMD_STRIP_RE, '').trim() }, 'app');
      } else {
        const result = resolveAgentIntent(pendingPrompt, books, hasBooks ? activeBook : undefined);
        if (result.action && !/解释|总结|人物|剧情/.test(pendingPrompt)) {
          openTool(result.action.tool, 'app');
        } else {
          setNavigation(conversation);
          submitConversation(pendingPrompt);
        }
      }
      onClearPendingPrompt();
    }
  }, [mode, pendingPrompt, books, hasBooks, activeBook, colorMode, onApplyPreference, openTool, onClearPendingPrompt]);

  useLayoutEffect(() => {
    if (mode !== 'closed') {
      if (!prevFocusRef.current && document.activeElement instanceof HTMLElement) {
        prevFocusRef.current = document.activeElement;
      }
      const frame = window.requestAnimationFrame(() => {
        if (sheetRef.current && !sheetRef.current.contains(document.activeElement)) {
          sheetRef.current.focus({ preventScroll: true });
        }
      });
      return () => window.cancelAnimationFrame(frame);
    }
    if (prevFocusRef.current) {
      const el = prevFocusRef.current;
      prevFocusRef.current = null;
      const frame = window.requestAnimationFrame(() => {
        if (el.isConnected) el.focus({ preventScroll: true });
      });
      return () => window.cancelAnimationFrame(frame);
    }
  }, [mode]);

  useLayoutEffect(() => {
    if (mode !== 'closed' && pendingTool) {
      openTool(pendingTool, 'app');
      onClearPendingTool();
    }
  }, [mode, pendingTool, onClearPendingTool, openTool]);

  useLayoutEffect(() => {
    if (mode !== 'closed' && pendingInputPrefill !== null) {
      openTool({ view: 'book-search', mode: 'direct', query: pendingInputPrefill }, 'app');
      onClearPendingInputPrefill();
    }
  }, [mode, pendingInputPrefill, openTool, onClearPendingInputPrefill]);

  useLayoutEffect(() => {
    if (mode === 'closed') return;
    if (inDirectSearch && toolPage?.scrollTop === undefined) inputRef.current?.focus({ preventScroll: true });
    else if (toolPage) backButtonRef.current?.focus({ preventScroll: true });
    else if (!sheetRef.current?.contains(document.activeElement)) sheetRef.current?.focus({ preventScroll: true });
  }, [toolPage, mode, inDirectSearch]);

  useEffect(() => {
    if (mode === 'closed') {
      setHasScrollTop(false);
      setHasScrollMore(false);
      return;
    }
    const el = bodyRef.current;
    if (!el) return;
    syncScrollHint();
    if (typeof ResizeObserver === 'undefined') return;
    const ro = new ResizeObserver(syncScrollHint);
    ro.observe(el);
    Array.from(el.children).forEach((child) => ro.observe(child));
    return () => ro.disconnect();
  }, [mode, toolPage, syncScrollHint]);

  useLayoutEffect(() => {
    const body = bodyRef.current;
    if (!body || castTool) return;
    const { top, follow } = conversationScrollRef.current;
    body.scrollTop = inConversation ? (follow ? body.scrollHeight : top) : toolPage?.scrollTop ?? 0;
    syncScrollHint();
  }, [mode, inConversation, toolPage, turns, castTool, syncScrollHint]);

  if (mode === 'closed') return null;

  const keyword = liveSearchTrimmed.toLowerCase();
  const localMatches = hasBooks ? books.filter((book) => !keyword || [book.title, book.author].some((value) => value.toLowerCase().includes(keyword))) : [];
  const localResults = keyword ? localMatches : localMatches.slice(0, 4);
  const sourceResults = keyword ? [...new Map(bookSources.filter((source) => source.enabled).flatMap((source) => source.books
    .filter((book) => [source.name, book.title, book.author].some((field) => field.toLowerCase().includes(keyword)))
    .map((book) => [book.url, { book, sourceName: source.name }] as const))).values()].slice(0, 30) : [];
  const onlineResults = catalog.query === catalogQuery && catalogQuery ? catalog.items : [];
  const searching = Boolean(catalogQuery && catalog.query !== catalogQuery);
  const catalogError = catalogQuery && catalog.query === catalogQuery ? catalog.error : undefined;

  const importSearchResult = async (id: string, importBook: () => Promise<string>) => {
    setAddedCatalogId(id);
    try {
      await importBook();
    } catch (error) {
      onShowToast(error instanceof Error ? error.message : '书籍导入失败');
    } finally {
      setAddedCatalogId(null);
    }
  };

  const bodyClassName = `agent-body${hasScrollTop ? ' has-scroll-top' : ''}${hasScrollMore ? ' has-scroll-more' : ''}`;

  return (
    <div ref={scrimRef} className="sheet-scrim sheet-scrim--agent" onClick={dismissSheet}>
      <section
        ref={sheetRef}
        tabIndex={-1}
        className={`agent-sheet lg-surface-sheet ${mode === 'full' ? 'is-full' : 'is-half'}`}
        onClick={(event) => {
          event.stopPropagation();
          if (commandMenuOpen && !(event.target instanceof Element && event.target.closest('.agent-composer-wrap'))) {
            dismissCommandMenu();
          }
        }}
        onTransitionEnd={syncScrollHint}
        role="dialog"
        aria-modal="true"
        aria-label="全局 AI 助手面板"
      >
        <header className="agent-header">
          {toolPage && (
            <button
              type="button"
              className="sheet-handle-zone sheet-handle-zone--top"
              aria-label="拖拽调整面板高度"
              {...sheetHandle}
            >
              <span className="sheet-grabber" />
            </button>
          )}
          <div className="agent-topbar">
            {toolPage && (
              <button ref={backButtonRef} type="button" className="ghost-icon-btn agent-topbar__back"
                aria-label={parentTool ? `返回${toolTitles[parentTool.view]}` : navigation.enteredFromApp ? '返回' : '返回对话'}
                onClick={goBack}>
                <ChevronLeftIcon size={18} />
              </button>
            )}

            <div className="agent-topbar__center">
              {toolPage ? (
                <h2 key={toolPage.tool.view} className="agent-tool-title">{toolTitles[toolPage.tool.view]}</h2>
              ) : (
                <button
                  type="button"
                  className="sheet-handle-zone"
                  aria-label="拖拽调整面板高度"
                  {...sheetHandle}
                >
                  <span className="sheet-grabber" />
                </button>
              )}
            </div>

            <div className="agent-topbar__actions">
              <button
                type="button"
                className="ghost-icon-btn"
                onClick={() => onChangeMode(mode === 'half' ? 'full' : 'half')}
                aria-label={mode === 'half' ? '展开为全屏' : '收起为半屏'}
              >
                {mode === 'half' ? <ExpandIcon size={16} /> : <CollapseIcon size={16} />}
              </button>
              <button
                type="button"
                className="ghost-icon-btn"
                onClick={dismissSheet}
                aria-label="关闭面板"
              >
                <CloseIcon size={16} />
              </button>
            </div>
          </div>
        </header>

        <div ref={stageRef} className="agent-stage" data-commands-open={commandMenuOpen}
          style={commandMenuOpen ? { '--agent-command-rows': Math.max(1, menuCommands.length) } as React.CSSProperties : undefined}>
          {castTool && castBook ? (
            <BookCastWorkspace
              key={castBook.id}
              book={castBook}
              focus={castTool.focus}
              charId={castTool.charId}
              chapterIndex={castTool.chapterIndex}
              draft={castDraftsRef.current[castBook.id]}
              onSaveDraft={handleSaveCastDraft}
              bodyRef={bodyRef}
              bodyClassName={bodyClassName}
              scrollTop={toolPage?.scrollTop}
              onScroll={syncScrollHint}
              onPickBook={() => openTool({ view: 'cast-picker' })}
              onConfigureAI={aiSettings?.source === 'none' ? () => openTool({ view: 'settings' }) : undefined}
              auditioningId={auditioningId}
              onAudition={triggerAudition}
              onStopAudition={stopAudition}
              onToggleLock={onToggleLockCast}
              onSelectVoice={onSwapCharacterVoice}
              onSaveCast={onSaveBookCast}
              onShowToast={onShowToast}
              onResume={onResumeBookJob}
              onStart={onStartCastJob}
              onListen={onJumpToPlayer}
            />
          ) : (
            <div
              ref={bodyRef}
              className={`${bodyClassName}${inConversation ? ' agent-chat-body' : ''}`}
              inert={commandMenuOpen}
              onScroll={(event) => {
                if (inConversation) {
                  const { scrollTop, scrollHeight, clientHeight } = event.currentTarget;
                  conversationScrollRef.current = { top: scrollTop, follow: scrollHeight - scrollTop - clientHeight < 12 };
                }
                syncScrollHint();
              }}
            >
              {inConversation && aiSettings?.source === 'none' && (
                <button type="button" className="btn-well lg-well btn-well--sm agent-ai-setup"
                  onClick={() => openTool({ view: 'settings' })}>添加 OpenRouter API 密钥 <ChevronRightIcon size={13} /></button>
              )}
              {inConversation && (
                <AgentConversation
                  turns={turns}
                  book={hasBooks ? activeBook : undefined}
                  contextSource={contextSource}
                  auditioningId={auditioningId}
                  onPrompt={submitConversation}
                  onOpenTool={openTool}
                  onAudition={triggerAudition}
                />
              )}

              {toolPage && ['settings', 'sources', 'tasks', 'book-details'].includes(activeFocalView) && (
                <div className="manage-stack">
                  {activeFocalView === 'settings' && (
                    <div className="manage-tabs agent-glass lg-plaque" role="group" aria-label="设置分类">
                      <button type="button" className={`btn-well lg-well btn-well--sm${settingsTab === 'ai' ? ' lg-state' : ''}`}
                        aria-pressed={settingsTab === 'ai'} onClick={() => setSettingsTab('ai')}>模型与密钥</button>
                      <button type="button" className={`btn-well lg-well btn-well--sm${settingsTab === 'preferences' ? ' lg-state' : ''}`}
                        aria-pressed={settingsTab === 'preferences'} onClick={() => setSettingsTab('preferences')}>偏好与数据</button>
                    </div>
                  )}
                  {activeFocalView === 'settings' && settingsTab === 'ai' && <AISettingsPanel onStatus={onAISettings} />}
                  {activeFocalView === 'settings' && settingsTab === 'preferences' && (
                      <section className="manage-card agent-glass lg-plaque">
                        <h3>显示模式</h3>
                        <div className="manage-actions">
                          {(['light', 'dark'] as const).map((appearance) => (
                            <button key={appearance} type="button" className={`btn-well lg-well${colorMode === appearance ? ' lg-state' : ''}`}
                              aria-pressed={colorMode === appearance} onClick={() => onApplyPreference(appearance)}>
                              <span className={`pref-chip__swatch is-${appearance}`} aria-hidden="true" />
                              {getColorModeLabel(appearance)}
                            </button>
                          ))}
                        </div>
                      </section>
                  )}
                  {(activeFocalView !== 'settings' || settingsTab === 'preferences') && renderManagement(toolPage.tool, openTool)}
                </div>
              )}
              {toolPage && (activeFocalView === 'cast-picker' || activeFocalView === 'book-search') && (
                <div className="focal-plaque lg-plaque agent-glass">
                  {activeFocalView === 'cast-picker' && (
                    <>
                      <div className="focal-card__head">
                        <h3 className="focal-card__title">选择书籍</h3>
                      </div>
                      {hasBooks ? (
                        <div className="hairline-list">
                          {[...books.filter((book) => !book.hasMultiVoice), ...books.filter((book) => book.hasMultiVoice)].map((book) => (
                            <button key={book.id} type="button" className="hairline-row agent-book-picker__row" onClick={() => openTool({ view: 'cast', bookId: book.id })}>
                              <BookCover book={book} size="xs" />
                              <span className="hairline-row__main">
                                <strong>{book.title}</strong>
                                <span className="hairline-row__desc">
                                  {book.audioReadyChapters > 0
                                    ? `${book.audioReadyChapters} / ${book.totalChapters} 章有声`
                                    : `共 ${book.totalChapters} 章 · ${book.sourceLabel}`}
                                </span>
                              </span>
                              <ChevronRightIcon size={14} />
                            </button>
                          ))}
                        </div>
                      ) : (
                        <button type="button" className="btn-primary btn-full" onClick={() => openTool({ view: 'book-search', mode: 'direct', query: '' })}>
                          从书源选书
                        </button>
                      )}
                    </>
                  )}

                  {activeFocalView === 'book-search' && (
                    <>
                      {inDirectSearch && (
                        <form className="agent-tool-search lg-well" onSubmit={(event) => {
                          event.preventDefault();
                          setSearchInput(liveSearchTrimmed);
                        }}>
                          <SearchIcon size={16} />
                          <input ref={inputRef} className="composer-input" type="search" value={searchInput} autoComplete="off"
                            aria-label="搜书名或作者" placeholder="搜书名或作者" onChange={(event) => setSearchInput(event.target.value)} />
                        </form>
                      )}

                      {(!isDirectSearch || Boolean(liveSearchTrimmed)) && (
                        <div className="focal-card__head">
                          <h3 className="focal-card__title">
                            {isDirectSearch ? '搜索结果' : liveSearchTrimmed ? `书目推荐 · ${liveSearchTrimmed}` : '书目推荐'}
                          </h3>
                        </div>
                      )}

                      <div className="hairline-list">
                        {localResults.map((book) => (
                          <div key={book.id} className="hairline-row">
                            <div className="hairline-row__main">
                              <div className="hairline-row__title">
                                <strong>{book.title}</strong>
                                <span className="search-item-author">{book.author}</span>
                              </div>
                              <span className="hairline-row__desc">{book.sourceLabel}</span>
                            </div>
                            <button type="button" className="pill-select-btn lg-well" onClick={() => onReadBook(book.id)}>阅读</button>
                          </div>
                        ))}
                        {sourceResults.filter(({ book }) => !localResults.some((saved) => saved.sourceUrl === book.url)).map(({ book, sourceName }) => {
                          const saved = books.find((entry) => entry.sourceUrl === book.url);
                          return (
                            <div key={book.url} className="hairline-row">
                              <div className="hairline-row__main">
                                <div className="hairline-row__title"><strong>{book.title}</strong><span className="search-item-author">{book.author}</span></div>
                                <span className="hairline-row__desc">{sourceName}</span>
                              </div>
                              <button type="button" className="pill-select-btn lg-well" disabled={addedCatalogId !== null && !saved}
                                onClick={() => saved ? onReadBook(saved.id) : void importSearchResult(book.url, () => onImportSource(book, sourceName))}>
                                {saved ? '阅读' : addedCatalogId === book.url ? '导入中…' : '加入书架'}
                              </button>
                            </div>
                          );
                        })}
                        {onlineResults.filter((item) => !localResults.some((book) => book.id === 'gutenberg-' + item.id)).map((item) => {
                          const saved = books.find((book) => book.id === 'gutenberg-' + item.id);
                          return (
                            <div key={item.id} className="hairline-row">
                              <div className="hairline-row__main">
                                <div className="hairline-row__title">
                                  <strong>{item.title}</strong>
                                  <span className="search-item-author">{item.author}</span>
                                </div>
                                <span className="hairline-row__desc">古腾堡计划</span>
                              </div>
                              <button type="button" className="pill-select-btn lg-well"
                                disabled={addedCatalogId !== null && !saved}
                                onClick={() => saved ? onReadBook(saved.id) : void importSearchResult(item.id, () => onImportCatalog(item))}>
                                {saved ? '阅读' : addedCatalogId === item.id ? '导入中…' : '加入书架'}
                              </button>
                            </div>
                          );
                        })}
                      </div>
                      {(searching || catalogError || (!localResults.length && !onlineResults.length && !sourceResults.length)) && (
                        <p className="search-empty-state__title" role="status">
                          {searching ? '正在搜索古腾堡书目…' : catalogError ?? (keyword ? `没找到「${liveSearchTrimmed}」` : '输入书名或作者')}
                        </p>
                      )}
                    </>
                  )}
                </div>
              )}
            </div>
          )}

          {inConversation && (
            <div className="agent-composer-wrap">
                <div id="agent-command-menu" className="agent-command-menu lg-plaque agent-glass" data-open={commandMenuOpen}
                  role="listbox" aria-label="助手快捷操作" aria-hidden={!commandMenuOpen} inert={!commandMenuOpen}>
                  {menuCommands.map((command, index) => (
                    <button key={command.view} id={`agent-command-${command.view}`} type="button" role="option"
                      aria-selected={selectedCommand === index} className="agent-command-option"
                      onClick={() => openCommand(command.view)}>
                      <span>/{command.label}</span>
                      <ChevronRightIcon size={13} />
                    </button>
                  ))}
                  {menuCommands.length === 0 && <div className="agent-command-empty" role="status">没有匹配的操作</div>}
                </div>
              <form
                className="agent-composer lg-plaque agent-glass"
                onSubmit={(event) => {
                  event.preventDefault();
                  if (commandMenuOpen) {
                    if (commandToSubmit) openCommand(commandToSubmit.view);
                  } else {
                    submitConversation(draft);
                  }
                }}
              >
                  <button
                    ref={commandButtonRef}
                    type="button"
                    className="composer-command-btn ghost-icon-btn"
                    aria-label="更多操作"
                    aria-haspopup="listbox"
                    aria-controls={commandMenuOpen ? 'agent-command-menu' : undefined}
                    aria-expanded={commandMenuOpen}
                    onClick={(event) => {
                      if (commandMenuOpen) dismissCommandMenu();
                      else {
                        setCommandMenuPinned(true);
                        setSelectedCommand(null);
                        if (event.detail === 0) inputRef.current?.focus({ preventScroll: true });
                      }
                    }}
                  >
                    <MoreIcon size={19} />
                  </button>
                <input
                  ref={inputRef}
                  type="text"
                  value={draft}
                  role={commandMenuOpen ? 'combobox' : undefined}
                  aria-expanded={commandMenuOpen ? true : undefined}
                  aria-controls={commandMenuOpen ? 'agent-command-menu' : undefined}
                  aria-activedescendant={commandMenuOpen && focusedCommand ? `agent-command-${focusedCommand.view}` : undefined}
                  autoComplete="off"
                  onChange={(event) => {
                    setDraft(event.target.value);
                    setCommandMenuDismissed(false);
                    setCommandMenuPinned(false);
                    setSelectedCommand(null);
                  }}
                  onKeyDown={(event) => {
                    if (!commandMenuOpen || !menuCommands.length || event.nativeEvent.isComposing) return;
                    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
                      event.preventDefault();
                      const step = event.key === 'ArrowDown' ? 1 : -1;
                      const index = selectedCommand === null
                        ? (step === 1 ? 0 : menuCommands.length - 1)
                        : (selectedCommand + step + menuCommands.length) % menuCommands.length;
                      setSelectedCommand(index);
                      document.getElementById(`agent-command-${menuCommands[index].view}`)?.scrollIntoView({ block: 'nearest' });
                    }
                  }}
                  placeholder="给助手发消息"
                  aria-label="给助手发消息"
                  className="composer-input"
                />
                <button
                  type="submit"
                  className="composer-send-btn lg-action"
                  disabled={commandMenuOpen ? !commandToSubmit : working || !draft.trim()}
                  aria-label="发送"
                >
                  <SendIcon size={16} />
                </button>
              </form>
            </div>
          )}
        </div>
      </section>
    </div>
  );
});

AgentSheet.displayName = 'AgentSheet';
