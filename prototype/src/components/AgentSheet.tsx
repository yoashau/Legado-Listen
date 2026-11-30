import { answerReadingQuestion } from '../data/agentModel';
import { searchCatalog, type CatalogBook } from '../data/services';
import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import type { BookItem, ChapterRange, ColorMode } from '../data/mockData';
import { findActiveSynthesisBook } from '../data/chapterQueue';
import { AGENT_COMMANDS, getCastShortcut, getCommandTool, resolveAgentIntent, type AgentTool, type CommandView, type SearchMode } from '../data/agentIntent';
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
  appearance: '外观',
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
  pendingInputPrefill: string | null;
  onClearPendingPrompt: () => void;
  onClearPendingInputPrefill: () => void;
  onResumeBookJob: (bookId: string) => void;
  onStartCastJob: (bookId: string, range: ChapterRange, cast: BookItem['cast']) => void;
  onApplyPreference: (mode: ColorMode) => void;
  onAdjustReaderFontSize?: (delta: number) => void;
  onToggleLockCast: (bookId: string, charId: string) => void;
  onSwapCharacterVoice: (bookId: string, charId: string, voiceId: string) => void;
  onJumpToPlayer: (bookId: string) => void;
  onReadBook: (bookId: string) => void;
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
  pendingInputPrefill,
  onClearPendingPrompt,
  onClearPendingInputPrefill,
  onResumeBookJob,
  onStartCastJob,
  onApplyPreference,
  onAdjustReaderFontSize,
  onToggleLockCast,
  onSwapCharacterVoice,
  onJumpToPlayer,
  onReadBook,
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
  const pendingAnswers = useRef(new Set<AbortController>());
  const [addedCatalogId, setAddedCatalogId] = useState<string | null>(null);
  const [catalog, setCatalog] = useState<{ query: string; items: CatalogBook[]; error?: string }>({ query: '', items: [] });

  useEffect(() => () => {
    for (const controller of pendingAnswers.current) controller.abort();
  }, []);
  const [draft, setDraft] = useState('');
  const [commandMenuPinned, setCommandMenuPinned] = useState(false);
  const [commandMenuDismissed, setCommandMenuDismissed] = useState(false);
  const [selectedCommand, setSelectedCommand] = useState<number | null>(null);
  const [searchKeyword, setSearchKeyword] = useState<string>('');
  const [searchMode, setSearchMode] = useState<SearchMode>('direct');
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
  const catalogQuery = activeFocalView === 'book-search' && mode !== 'closed' ? liveSearchTrimmed : '';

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
        const parent = active.tool.view === 'book-search' && active.tool.mode === 'direct'
          ? { ...active.tool, query: searchInput } : active.tool;
        const scrollTop = bodyRef.current?.scrollTop ?? 0;
        return { ...current, pages: [...current.pages.slice(0, -1), { tool: parent, scrollTop }, { tool }] };
      });
    };
    if (entry === 'app') {
      cancelMotion();
      commit();
    } else move(1, commit);
  }, [cancelMotion, configureTool, dismissCommandMenu, move, searchInput, stopAudition]);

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
    openTool(getCommandTool(view, lastInterrupted ?? target, castShortcut, speaker));
  };

  const submitConversation = (rawText: string) => {
    const text = rawText.trim();
    if (!text) return;
    if (SEARCH_CMD_MATCH_RE.test(text)) {
      setDraft('');
      openTool({ view: 'book-search', mode: 'direct', query: text.replace(SEARCH_CMD_STRIP_RE, '').trim() });
      return;
    }
    const context = conversationContextRef.current;
    const previousBook = context?.activeBookId === activeBook.id ? books.find((book) => book.id === context.toolBookId) : undefined;
    const book = hasBooks ? previousBook ?? activeBook : undefined;
    const isReadingQuestion = /总结|摘要|回忆前文|剧情|解释|出场人物|人物关系|梳理人物|前文设定/.test(text);
    const response = resolveAgentIntent(text, books, book);
    const tool = response.action?.tool;
    const id = ++turnId.current;
    setDraft('');
    dismissCommandMenu();
    conversationScrollRef.current.follow = true;

    if (!isReadingQuestion && (tool || response.preference || response.readerFontDelta)) {
      if (tool && 'bookId' in tool) conversationContextRef.current = { activeBookId: activeBook.id, toolBookId: tool.bookId };
      if (response.preference && response.preference !== colorMode) onApplyPreference(response.preference);
      if (response.readerFontDelta) onAdjustReaderFontSize?.(response.readerFontDelta);
      setTurns((current) => [...current, { ...response, id, prompt: text }]);
      return;
    }

    const controller = new AbortController();
    pendingAnswers.current.add(controller);
    const questionBook = contextSource === 'reader' && hasBooks ? activeBook : book;
    const recent = answered.current.filter((turn) => turn.bookId === questionBook?.id).slice(-3);
    const update = (reply: string) => setTurns((current) => current.map((turn) => turn.id === id ? { ...turn, reply } : turn));
    setTurns((current) => [...current, { id, prompt: text, reply: '正在读取上下文…' }]);
    void answerReadingQuestion(text, questionBook, recent, controller.signal).then(({ reply }) => {
      if (controller.signal.aborted) return;
      answered.current = [...answered.current.slice(-19), { bookId: questionBook?.id, prompt: text, reply }];
      update(reply);
    }).catch((error) => {
      if (!controller.signal.aborted) update(error instanceof Error ? error.message : '助手暂时不可用，请重试');
    }).finally(() => pendingAnswers.current.delete(controller));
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
  }, [mode, pendingPrompt, books, hasBooks, activeBook, colorMode, onApplyPreference, onAdjustReaderFontSize, openTool, onClearPendingPrompt]);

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
  const onlineResults = catalog.query === catalogQuery && catalogQuery ? catalog.items : [];
  const searching = Boolean(catalogQuery && catalog.query !== catalogQuery);
  const catalogError = catalogQuery && catalog.query === catalogQuery ? catalog.error : undefined;

  const importSearchResult = async (book: CatalogBook) => {
    setAddedCatalogId(book.id);
    try {
      await onImportCatalog(book);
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

              {toolPage && (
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

                  {/* Appearance */}
                  {activeFocalView === 'appearance' && (
                    <>
                      <div className="focal-card__head">
                        <h3 className="focal-card__title">显示模式</h3>
                      </div>
                      <div className="hairline-list">
                        {(['light', 'dark'] as const).map((appearance) => {
                          const current = colorMode === appearance;
                          return (
                            <div className="hairline-row" key={appearance}>
                              <span className={`pref-chip__swatch is-${appearance}`} aria-hidden="true" />
                              <strong className="agent-tool-row__label">{getColorModeLabel(appearance)}</strong>
                              <button
                                type="button"
                                className={`pill-select-btn lg-well ${current ? 'pref-chip is-current is-selected lg-state' : 'pref-chip'}`}
                                aria-pressed={current}
                                aria-label={getColorModeLabel(appearance)}
                                onClick={() => {
                                  if (!current) onApplyPreference(appearance);
                                }}
                              >
                                {current ? '当前' : '选用'}
                              </button>
                            </div>
                          );
                        })}
                      </div>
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
                                onClick={() => saved ? onReadBook(saved.id) : void importSearchResult(item)}>
                                {saved ? '阅读' : addedCatalogId === item.id ? '导入中…' : '加入书架'}
                              </button>
                            </div>
                          );
                        })}
                      </div>
                      {(searching || catalogError || (!localResults.length && !onlineResults.length)) && (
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
                  disabled={commandMenuOpen ? !commandToSubmit : !draft.trim()}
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
