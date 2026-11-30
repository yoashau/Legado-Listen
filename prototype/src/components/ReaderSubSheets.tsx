import React, { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import type { BookItem, ChapterItem, ColorMode } from '../data/mockData';
import {
  DEFAULT_READER_SETTINGS,
  PAPER_THEMES,
  READER_SEARCH_SUGGESTIONS,
  getChapterParagraphs,
  type PaperThemeId,
  type ReaderBookmark,
  type ReaderFontFamily,
  type ReaderHighlight,
  type ReaderMarginPreset,
  type ReaderSettings,
} from '../data/readerContent';
import { OpticalSlider } from './OpticalSlider';
import { animateSheetDismiss, useSheetDrag, type SheetSnapMode } from './useSheetDrag';
import {
  AgentSparkIcon,
  CheckIcon,
  CloseIcon,
  HeadphonesIcon,
  SearchIcon,
  SortOrderIcon,
  SunIcon,
  TrashIcon,
} from './Icons';

export type ReaderDrawer = 'none' | 'toc' | 'typography' | 'search';
type TocSubTab = 'chapters' | 'bookmarks' | 'highlights';

interface ReaderSubSheetsProps {
  drawer: ReaderDrawer;
  backActionRef?: React.RefObject<(() => boolean) | null>;
  book: BookItem;
  chapters: ChapterItem[];
  currentChapterIndex: number;
  colorMode: ColorMode;
  activePaper: PaperThemeId;
  settings: ReaderSettings;
  bookmarks: ReaderBookmark[];
  highlights: ReaderHighlight[];
  onClose: () => void;
  onSelectChapter: (chapterIndex: number, scrollRatio?: number, paragraphIndex?: number) => void;
  onSelectPaper: (paperId: PaperThemeId) => void;
  onChangeSettings: (patch: Partial<ReaderSettings>) => void;
  onResetTypography: () => void;
  onRemoveBookmark: (id: string) => void;
  onRemoveHighlight: (id: string) => void;
  onAskAiPassage: (chapterTitle: string, excerpt: string) => void;
}

const LINE_HEIGHT_OPTIONS = [
  { value: 1.55, label: '紧凑' },
  { value: 1.82, label: '适中' },
  { value: 2.12, label: '舒展' },
  { value: 2.4, label: '宽松' },
] as const;

const FONT_OPTIONS: readonly { value: ReaderFontFamily; label: string }[] = [
  { value: 'serif', label: '宋体' },
  { value: 'sans', label: '黑体' },
  { value: 'kai', label: '楷韵' },
];

const MARGIN_OPTIONS: readonly { value: ReaderMarginPreset; label: string }[] = [
  { value: 'narrow', label: '窄' },
  { value: 'standard', label: '适中' },
  { value: 'wide', label: '宽' },
];

interface SearchHit {
  chapterIndex: number;
  chapterTitle: string;
  paragraphIndex: number;
  text: string;
}

function renderHighlightedSnippet(text: string, query: string): React.ReactNode {
  const idx = text.toLowerCase().indexOf(query.toLowerCase());
  if (idx < 0 || !query) return text;
  const start = Math.max(0, idx - 18);
  const prefix = start > 0 ? '…' : '';
  const slice = text.slice(start);
  const relIdx = idx - start;
  return (
    <>
      {prefix}
      {slice.slice(0, relIdx)}
      <mark className="reader-search-mark">{slice.slice(relIdx, relIdx + query.length)}</mark>
      {slice.slice(relIdx + query.length)}
    </>
  );
}

export const ReaderSubSheets: React.FC<ReaderSubSheetsProps> = ({
  drawer,
  backActionRef,
  book,
  chapters,
  currentChapterIndex,
  activePaper,
  settings,
  bookmarks,
  highlights,
  onClose,
  onSelectChapter,
  onSelectPaper,
  onChangeSettings,
  onResetTypography,
  onRemoveBookmark,
  onRemoveHighlight,
  onAskAiPassage,
}) => {
  const scrimRef = useRef<HTMLDivElement>(null);
  const sheetRef = useRef<HTMLDivElement>(null);
  const closingRef = useRef<Animation | null>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);
  const currentChapRowRef = useRef<HTMLDivElement>(null);
  const [drawerExpanded, setDrawerExpanded] = useState(false);
  const [tocTab, setTocTab] = useState<TocSubTab>('chapters');
  const [tocReversed, setTocReversed] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');

  const isExpandableDrawer = drawer === 'toc' || drawer === 'search';
  const sheetSnapMode: SheetSnapMode = !isExpandableDrawer
    ? 'closed'
    : drawerExpanded
      ? 'full'
      : 'half';

  const dismissDrawer = useCallback(() => {
    if (closingRef.current) return;
    closingRef.current = animateSheetDismiss(sheetRef.current, scrimRef.current, () => {
      closingRef.current = null;
      onClose();
    });
  }, [onClose]);

  const handleSheetSnapChange = useCallback((next: SheetSnapMode) => {
    if (next === 'closed') {
      dismissDrawer();
      return;
    }
    setDrawerExpanded(next === 'full');
  }, [dismissDrawer]);

  const sheetHandle = useSheetDrag(
    sheetSnapMode,
    sheetRef,
    scrimRef,
    handleSheetSnapChange,
    dismissDrawer,
    drawer,
  );

  useLayoutEffect(() => {
    closingRef.current?.cancel();
    closingRef.current = null;
    setDrawerExpanded(false);
  }, [drawer]);

  useLayoutEffect(() => {
    if (!backActionRef) return;
    if (!isExpandableDrawer || !drawerExpanded) {
      backActionRef.current = null;
      return;
    }
    backActionRef.current = () => {
      setDrawerExpanded(false);
      return true;
    };
    return () => {
      backActionRef.current = null;
    };
  }, [backActionRef, isExpandableDrawer, drawerExpanded]);

  useEffect(() => {
    if (drawer === 'none') return;
    const frame = window.requestAnimationFrame(() => {
      if (drawer === 'search') {
        searchInputRef.current?.focus({ preventScroll: true });
      } else {
        sheetRef.current?.focus({ preventScroll: true });
        if (drawer === 'toc' && tocTab === 'chapters') {
          currentChapRowRef.current?.scrollIntoView({ block: 'center', behavior: 'instant' });
        }
      }
    });
    return () => window.cancelAnimationFrame(frame);
  }, [drawer, tocTab]);

  const orderedChapters = useMemo(
    () => (tocReversed ? [...chapters].reverse() : chapters),
    [chapters, tocReversed]
  );

  const bookBookmarks = useMemo(
    () => bookmarks.filter((b) => b.bookId === book.id),
    [bookmarks, book.id]
  );

  const bookHighlights = useMemo(
    () => highlights.filter((h) => h.bookId === book.id),
    [highlights, book.id]
  );

  const searchHits = useMemo<SearchHit[]>(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return [];
    const hits: SearchHit[] = [];
    const searchableChapters = book.chapters.length > 0 ? book.chapters : chapters.slice(0, 12);
    for (const ch of searchableChapters) {
      const paras = getChapterParagraphs(book, ch);
      paras.forEach((para, idx) => {
        if (para.toLowerCase().includes(q)) {
          hits.push({
            chapterIndex: ch.index,
            chapterTitle: ch.title,
            paragraphIndex: idx,
            text: para,
          });
        }
      });
      if (hits.length >= 24) break;
    }
    return hits;
  }, [book, chapters, searchQuery]);

  if (drawer === 'none') return null;

  const isDefaultTypography =
    settings.fontSize === DEFAULT_READER_SETTINGS.fontSize &&
    settings.lineHeight === DEFAULT_READER_SETTINGS.lineHeight &&
    settings.fontFamily === DEFAULT_READER_SETTINGS.fontFamily &&
    settings.margin === DEFAULT_READER_SETTINGS.margin &&
    settings.brightness === DEFAULT_READER_SETTINGS.brightness;

  const suggestions = READER_SEARCH_SUGGESTIONS[book.id] ?? [book.title.slice(0, 2), '夜色', '声音'];

  return (
    <div ref={scrimRef} className="sheet-scrim" onClick={dismissDrawer}>
      <div
        ref={sheetRef}
        tabIndex={-1}
        className={[
          'reader-subsheet lg-surface-sheet',
          isExpandableDrawer ? 'reader-subsheet--expandable' : '',
          isExpandableDrawer ? (drawerExpanded ? 'is-full' : 'is-half') : '',
          drawer === 'toc' ? 'reader-subsheet--toc' : '',
          drawer === 'search' ? 'reader-subsheet--search' : '',
        ]
          .filter(Boolean)
          .join(' ')}
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-labelledby="reader-subsheet-title"
      >
        {isExpandableDrawer && (
          <button
            type="button"
            className="sheet-handle-zone"
            aria-label="拖拽调整面板高度"
            {...sheetHandle}
          >
            <span className="sheet-grabber" />
          </button>
        )}

        {/* ================================================================
            SHEET 1: TOC / BOOKMARKS / HIGHLIGHTS
            ================================================================ */}
        {drawer === 'toc' && (
          <>
            <header className="subsheet-header row-between">
              <h3 id="reader-subsheet-title" className="subsheet-title">{book.title}</h3>
              <div className="reader-toc-tools">
                {tocTab === 'chapters' && (
                  <button
                    type="button"
                    className={`ghost-icon-btn ${tocReversed ? 'lg-state' : ''}`}
                    aria-pressed={tocReversed}
                    aria-label={tocReversed ? '切换为正序' : '切换为倒序'}
                    onClick={() => setTocReversed((v) => !v)}
                  >
                    <SortOrderIcon size={15} />
                  </button>
                )}
                <button type="button" className="ghost-icon-btn" aria-label="关闭" onClick={dismissDrawer}>
                  <CloseIcon size={16} />
                </button>
              </div>
            </header>

            <div className="reader-subsheet-tabs">
              <div className="reader-seg" role="tablist" aria-label="目录与笔记">
                <button
                  type="button"
                  role="tab"
                  aria-selected={tocTab === 'chapters'}
                  className={`reader-seg__btn num-tabular ${tocTab === 'chapters' ? 'is-active lg-droplet' : ''}`}
                  onClick={() => setTocTab('chapters')}
                >
                  目录 {book.totalChapters}
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={tocTab === 'bookmarks'}
                  className={`reader-seg__btn num-tabular ${tocTab === 'bookmarks' ? 'is-active lg-droplet' : ''}`}
                  onClick={() => setTocTab('bookmarks')}
                >
                  书签{bookBookmarks.length > 0 ? ` ${bookBookmarks.length}` : ''}
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={tocTab === 'highlights'}
                  className={`reader-seg__btn num-tabular ${tocTab === 'highlights' ? 'is-active lg-droplet' : ''}`}
                  onClick={() => setTocTab('highlights')}
                >
                  划线{bookHighlights.length > 0 ? ` ${bookHighlights.length}` : ''}
                </button>
              </div>
            </div>

            <div className="subsheet-body">

              {tocTab === 'chapters' && (
                <div className="hairline-list">
                  {orderedChapters.map((ch) => {
                    const isCurrent = ch.index === currentChapterIndex;
                    const hasAudio = ch.status === 'ready';
                    return (
                      <div
                        key={ch.index}
                        ref={isCurrent ? currentChapRowRef : undefined}
                        className={`reader-toc-row ${isCurrent ? 'is-current' : ''}`}
                      >
                        <button
                          type="button"
                          className="reader-toc-row__btn"
                          aria-current={isCurrent ? 'page' : undefined}
                          onClick={() => {
                            onSelectChapter(ch.index, 0);
                            onClose();
                          }}
                        >
                          <span className="reader-toc-row__title">{ch.title}</span>
                        </button>
                        {hasAudio && (
                          <span className="reader-toc-audio-icon" aria-label="已有声">
                            <HeadphonesIcon size={13} filled />
                          </span>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}

              {tocTab === 'bookmarks' && (
                bookBookmarks.length > 0 ? (
                  <div className="hairline-list">
                    {bookBookmarks.map((bm) => (
                      <div key={bm.id} className="reader-note-card">
                        <div className="reader-note-card__head">
                          <span className="reader-note-card__meta">{bm.chapterTitle}</span>
                          <button
                            type="button"
                            className="circle-utility-btn lg-well"
                            aria-label="删除书签"
                            onClick={() => onRemoveBookmark(bm.id)}
                          >
                            <TrashIcon size={13} />
                          </button>
                        </div>
                        <button
                          type="button"
                          className="reader-note-card__quote lg-well"
                          onClick={() => {
                            onSelectChapter(bm.chapterIndex, bm.scrollRatio, bm.paragraphIndex);
                            onClose();
                          }}
                        >
                          {bm.excerpt}
                        </button>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="reader-empty-pane">
                    <span>暂无书签</span>
                  </div>
                )
              )}

              {tocTab === 'highlights' && (
                bookHighlights.length > 0 ? (
                  <div className="hairline-list">
                    {bookHighlights.map((hl) => (
                      <div key={hl.id} className="reader-note-card">
                        <div className="reader-note-card__head">
                          <span className="reader-note-card__meta">{hl.chapterTitle}</span>
                          <div className="reader-note-card__btns">
                            <button
                              type="button"
                              className="pill-select-btn lg-well"
                              onClick={() => {
                                onClose();
                                onAskAiPassage(hl.chapterTitle, hl.text);
                              }}
                            >
                              <AgentSparkIcon size={12} />
                              <span>问 AI</span>
                            </button>
                            <button
                              type="button"
                              className="circle-utility-btn lg-well"
                              aria-label="删除划线"
                              onClick={() => onRemoveHighlight(hl.id)}
                            >
                              <TrashIcon size={13} />
                            </button>
                          </div>
                        </div>
                        <button
                          type="button"
                          className="reader-note-card__quote lg-well"
                          onClick={() => {
                            onSelectChapter(hl.chapterIndex, undefined, hl.paragraphIndex);
                            onClose();
                          }}
                        >
                          {hl.text}
                        </button>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="reader-empty-pane">
                    <span>暂无划线</span>
                  </div>
                )
              )}
            </div>
          </>
        )}

        {/* ================================================================
            SHEET 2: TYPOGRAPHY & PAPER APPEARANCE
            ================================================================ */}
        {drawer === 'typography' && (
          <>
            <header className="subsheet-header row-between">
              <h3 id="reader-subsheet-title" className="subsheet-title">排版</h3>
              <div className="reader-toc-tools">
                {!isDefaultTypography && (
                  <button
                    type="button"
                    className="reader-toc-chip lg-well"
                    onClick={onResetTypography}
                  >
                    重置
                  </button>
                )}
                <button type="button" className="ghost-icon-btn" aria-label="关闭" onClick={dismissDrawer}>
                  <CloseIcon size={16} />
                </button>
              </div>
            </header>

            <div className="subsheet-body">
              {/* Brightness */}
              <div className="reader-pref-section">
                <div className="reader-brightness-row">
                  <SunIcon size={14} />
                  <div className="reader-slider-wrap">
                    <OpticalSlider
                      value={settings.brightness}
                      min={35}
                      max={100}
                      step={5}
                      ariaLabel="亮度"
                      ariaValueText={`${settings.brightness}%`}
                      onChange={(brightness) => onChangeSettings({ brightness })}
                    />
                  </div>
                  <SunIcon size={18} />
                </div>
              </div>

              {/* Paper Themes */}
              <div className="reader-pref-section">
                <div className="reader-paper-grid" role="radiogroup" aria-label="纸张主题">
                  {PAPER_THEMES.map((theme) => {
                    const selected = activePaper === theme.id;
                    return (
                      <button
                        key={theme.id}
                        type="button"
                        role="radio"
                        aria-checked={selected}
                        aria-label={theme.label}
                        className={`reader-paper-swatch ${selected ? 'is-selected' : ''}`}
                        onClick={() => onSelectPaper(theme.id)}
                      >
                        <span
                          className="reader-paper-swatch__chip"
                          style={{
                            background: theme.paper,
                            color: theme.text,
                            border: `1px solid ${theme.swatchBorder}`,
                          }}
                        >
                          <span>文</span>
                          {selected && (
                            <span className="reader-paper-swatch__check" aria-hidden="true">
                              <CheckIcon size={10} />
                            </span>
                          )}
                        </span>
                        <span className="reader-paper-swatch__name">{theme.label}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Font Size */}
              <div className="reader-pref-section">
                <div className="reader-fontsize-row">
                  <button
                    type="button"
                    className="reader-fontsize-btn lg-well"
                    disabled={settings.fontSize <= 14}
                    aria-label="减小字号"
                    onClick={() =>
                      onChangeSettings({ fontSize: Math.max(14, settings.fontSize - 1) })
                    }
                  >
                    A-
                  </button>
                  <div className="reader-slider-wrap">
                    <OpticalSlider
                      value={settings.fontSize}
                      min={14}
                      max={26}
                      step={1}
                      ariaLabel="字号"
                      ariaValueText={`${settings.fontSize}`}
                      onChange={(fontSize) => onChangeSettings({ fontSize })}
                    />
                  </div>
                  <button
                    type="button"
                    className="reader-fontsize-btn lg-well"
                    disabled={settings.fontSize >= 26}
                    aria-label="增大字号"
                    onClick={() =>
                      onChangeSettings({ fontSize: Math.min(26, settings.fontSize + 1) })
                    }
                  >
                    A+
                  </button>
                </div>
              </div>

              {/* Line Height */}
              <div className="reader-pref-section">
                <div className="reader-inline-control">
                  <span className="reader-pref-label">行距</span>
                  <div className="reader-seg" role="radiogroup" aria-label="行距">
                    {LINE_HEIGHT_OPTIONS.map((opt) => {
                      const active = Math.abs(settings.lineHeight - opt.value) < 0.05;
                      return (
                        <button
                          key={opt.value}
                          type="button"
                          role="radio"
                          aria-checked={active}
                          className={`reader-seg__btn ${active ? 'is-active lg-droplet' : ''}`}
                          onClick={() => onChangeSettings({ lineHeight: opt.value })}
                        >
                          {opt.label}
                        </button>
                      );
                    })}
                  </div>
                </div>
              </div>

              {/* Font Family */}
              <div className="reader-pref-section">
                <div className="reader-inline-control">
                  <span className="reader-pref-label">字体</span>
                  <div className="reader-seg" role="radiogroup" aria-label="正文字体">
                    {FONT_OPTIONS.map((opt) => {
                      const active = settings.fontFamily === opt.value;
                      return (
                        <button
                          key={opt.value}
                          type="button"
                          role="radio"
                          aria-checked={active}
                          className={`reader-seg__btn ${active ? 'is-active lg-droplet' : ''}`}
                          onClick={() => onChangeSettings({ fontFamily: opt.value })}
                        >
                          {opt.label}
                        </button>
                      );
                    })}
                  </div>
                </div>
              </div>

              {/* Page Margins */}
              <div className="reader-pref-section">
                <div className="reader-inline-control">
                  <span className="reader-pref-label">边距</span>
                  <div className="reader-seg" role="radiogroup" aria-label="页边距">
                    {MARGIN_OPTIONS.map((opt) => {
                      const active = settings.margin === opt.value;
                      return (
                        <button
                          key={opt.value}
                          type="button"
                          role="radio"
                          aria-checked={active}
                          className={`reader-seg__btn ${active ? 'is-active lg-droplet' : ''}`}
                          onClick={() => onChangeSettings({ margin: opt.value })}
                        >
                          {opt.label}
                        </button>
                      );
                    })}
                  </div>
                </div>
              </div>
            </div>
          </>
        )}

        {/* ================================================================
            SHEET 3: IN-BOOK SEARCH
            ================================================================ */}
        {drawer === 'search' && (
          <>
            <header className="subsheet-header row-between">
              <h3 id="reader-subsheet-title" className="subsheet-title">书内搜索</h3>
              <button type="button" className="ghost-icon-btn" aria-label="关闭" onClick={dismissDrawer}>
                <CloseIcon size={16} />
              </button>
            </header>

            <div className="subsheet-body">
              <form
                className="agent-tool-search lg-well"
                onSubmit={(e) => e.preventDefault()}
              >
                <SearchIcon size={16} />
                <input
                  ref={searchInputRef}
                  type="search"
                  className="composer-input"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="搜索正文"
                  aria-label="书内关键词搜索"
                />
                {searchQuery && (
                  <button
                    type="button"
                    className="ghost-icon-btn"
                    aria-label="清空搜索"
                    onClick={() => setSearchQuery('')}
                  >
                    <CloseIcon size={12} />
                  </button>
                )}
              </form>

              {!searchQuery.trim() ? (
                <div className="reader-search-chips">
                  {suggestions.map((kw) => (
                    <button
                      key={kw}
                      type="button"
                      className="reader-search-chip lg-well"
                      onClick={() => setSearchQuery(kw)}
                    >
                      {kw}
                    </button>
                  ))}
                </div>
              ) : searchHits.length > 0 ? (
                <div className="hairline-list">
                  {searchHits.map((hit, i) => (
                    <button
                      key={`${hit.chapterIndex}-${hit.paragraphIndex}-${i}`}
                      type="button"
                      className="reader-search-hit"
                      onClick={() => {
                        onSelectChapter(hit.chapterIndex, undefined, hit.paragraphIndex);
                        onClose();
                      }}
                    >
                      <span className="reader-search-hit__chap">{hit.chapterTitle}</span>
                      <span className="reader-search-hit__snippet">
                        {renderHighlightedSnippet(hit.text, searchQuery.trim())}
                      </span>
                    </button>
                  ))}
                </div>
              ) : (
                <div className="reader-empty-pane">
                  <span>未找到「{searchQuery.trim()}」</span>
                  <button
                    type="button"
                    className="btn-primary btn-primary--sm"
                    onClick={() => {
                      const q = searchQuery.trim();
                      onClose();
                      onAskAiPassage(book.currentChapterTitle, `在《${book.title}》中帮我回忆关于「${q}」的前文设定`);
                    }}
                  >
                    <AgentSparkIcon size={13} />
                    <span>问 AI</span>
                  </button>
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
};
