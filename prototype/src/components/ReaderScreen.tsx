import { writePreference } from '../data/storage';
import React, { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import type { BookItem, ColorMode } from '../data/mockData';
import { getChapterScope } from '../data/chapterQueue';
import {
  PAPER_THEMES,
  getAutoScrollPxPerSec,
  getChapterParagraphs,
  type PaperThemeId,
  type ReaderBookmark,
  type ReaderHighlight,
  type ReaderSettings,
} from '../data/readerContent';
import { OpticalSlider } from './OpticalSlider';
import { ReaderSubSheets, type ReaderDrawer } from './ReaderSubSheets';
import {
  AgentSparkIcon,
  AutoScrollIcon,
  BookmarkIcon,
  ChevronDownIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  CloseIcon,
  CopyIcon,
  HeadphonesIcon,
  HighlighterIcon,
  MinusIcon,
  MoonIcon,
  PauseIcon,
  PlayIcon,
  PlusIcon,
  SearchIcon,
  SunIcon,
  TocIcon,
  TypographyIcon,
} from './Icons';

interface ReaderScreenProps {
  book: BookItem | null;
  inert: boolean;
  colorMode: ColorMode;
  settings: ReaderSettings;
  bookmarks: ReaderBookmark[];
  highlights: ReaderHighlight[];
  initialHudOpen?: boolean;
  initialDrawer?: ReaderDrawer;
  initialAutoScroll?: boolean;
  savedScrollPositionsRef?: React.MutableRefObject<Record<string, number>>;
  backActionRef: React.RefObject<(() => boolean) | null>;
  onClose: () => void;
  onChangeColorMode: (mode: ColorMode) => void;
  onChangeSettings: (patch: Partial<ReaderSettings>) => void;
  onResetTypography: () => void;
  onToggleBookmark: (entry: Omit<ReaderBookmark, 'id' | 'createdAt'>) => void;
  onRemoveBookmark: (id: string) => void;
  onToggleHighlight: (entry: Omit<ReaderHighlight, 'id' | 'createdAt'>) => void;
  onRemoveHighlight: (id: string) => void;
  onUpdateReadingProgress: (
    bookId: string,
    chapterIndex: number,
    chapterTitle: string,
    readPercent: number
  ) => void;
  onStartListening: (bookId: string, chapterIndex?: number) => void;
  onOpenAiAssistant: (prompt?: string) => void;
  onShowToast: (msg: string) => void;
}

interface ParaTarget {
  chapterIndex: number;
  paragraphIndex: number;
}

interface TextSelectionTarget extends ParaTarget {
  text: string;
  startOffset: number;
  endOffset: number;
  wholeParagraph?: boolean;
}

function renderParagraphContent(
  text: string,
  paraHighlights: ReaderHighlight[],
  onSelectHighlight: (hl: ReaderHighlight) => void
): React.ReactNode {
  if (!paraHighlights.length) return text;
  const spans = paraHighlights
    .map((hl) => ({
      hl,
      start: Math.max(0, Math.min(text.length, hl.startOffset ?? 0)),
      end: Math.max(0, Math.min(text.length, hl.endOffset ?? text.length)),
    }))
    .filter((s) => s.end > s.start)
    .sort((a, b) => a.start - b.start);
  if (!spans.length) return text;

  const nodes: React.ReactNode[] = [];
  let cursor = 0;
  for (const span of spans) {
    const start = Math.max(cursor, span.start);
    if (start >= span.end) continue;
    if (start > cursor) {
      nodes.push(text.slice(cursor, start));
    }
    nodes.push(
      <mark
        key={span.hl.id}
        className="reader-text-highlight"
        onClick={(e) => {
          e.stopPropagation();
          onSelectHighlight(span.hl);
        }}
      >
        {text.slice(start, span.end)}
      </mark>
    );
    cursor = span.end;
  }
  if (cursor < text.length) {
    nodes.push(text.slice(cursor));
  }
  return nodes;
}

interface PendingScrollTarget {
  chapterIndex: number;
  ratio?: number;
  paragraphIndex?: number;
  smooth?: boolean;
}

function buildChapterWindow(center: number, total: number): number[] {
  const safeTotal = Math.max(1, total);
  const clamped = Math.max(1, Math.min(safeTotal, center));
  const list: number[] = [];
  if (clamped > 1) list.push(clamped - 1);
  list.push(clamped);
  if (clamped < safeTotal) list.push(clamped + 1);
  return list;
}

const STREAM_THRESHOLD_PX = 520;
const MAX_LOADED_CHAPTERS = 11;

export const ReaderScreen: React.FC<ReaderScreenProps> = ({
  book,
  inert,
  colorMode,
  settings,
  bookmarks,
  highlights,
  initialHudOpen = false,
  initialDrawer = 'none',
  initialAutoScroll = false,
  savedScrollPositionsRef,
  backActionRef,
  onClose,
  onChangeColorMode,
  onChangeSettings,
  onResetTypography,
  onToggleBookmark,
  onRemoveBookmark,
  onToggleHighlight,
  onRemoveHighlight,
  onUpdateReadingProgress,
  onStartListening,
  onOpenAiAssistant,
  onShowToast,
}) => {
  const layerRef = useRef<HTMLDivElement>(null);
  const viewportRef = useRef<HTMLDivElement>(null);
  const subsheetBackRef = useRef<(() => boolean) | null>(null);
  const chapterRefs = useRef<Record<number, HTMLElement | null>>({});
  const paraRefs = useRef<Record<string, HTMLParagraphElement | null>>({});
  const prevFocusRef = useRef<HTMLElement | null>(null);

  const [hudOpen, setHudOpen] = useState(initialHudOpen);
  const [drawer, setDrawer] = useState<ReaderDrawer>(initialDrawer);
  const [autoScrollActive, setAutoScrollActive] = useState(initialAutoScroll);
  const [autoScrollPaused, setAutoScrollPaused] = useState(false);
  const [autoScrollDockExpanded, setAutoScrollDockExpanded] = useState(initialAutoScroll);
  const [selectedPara, setSelectedPara] = useState<TextSelectionTarget | null>(null);
  const [flashPara, setFlashPara] = useState<ParaTarget | null>(null);

  const [chapterIndex, setChapterIndex] = useState<number>(book?.currentChapterIndex ?? 1);
  const [loadedIndices, setLoadedIndices] = useState<number[]>(() =>
    book ? buildChapterWindow(book.currentChapterIndex, book.totalChapters) : []
  );
  const [scrollRatio, setScrollRatio] = useState(0);
  const [scrolledPastTitle, setScrolledPastTitle] = useState(false);
  const [fadeTop, setFadeTop] = useState(false);
  const [fadeBottom, setFadeBottom] = useState(false);

  const pointerStartRef = useRef<{ x: number; y: number; time: number } | null>(null);
  const longPressTimerRef = useRef<number | null>(null);
  const longPressFiredRef = useRef<boolean>(false);
  const manualHoldUntilRef = useRef<number>(0);
  const autoScrollFracRef = useRef<number>(0);
  const lastScrollTopRef = useRef<number>(0);
  const pendingScrollTargetRef = useRef<PendingScrollTarget | null>(null);
  const anchorPreserveRef = useRef<{ prevScrollHeight: number; prevScrollTop: number } | null>(
    null
  );
  const initializedBookIdRef = useRef<string | null>(null);
  const loadedIndicesRef = useRef<number[]>(loadedIndices);
  loadedIndicesRef.current = loadedIndices;
  const activeChapterRef = useRef<number>(chapterIndex);
  activeChapterRef.current = chapterIndex;
  const flashTimerRef = useRef<number | null>(null);

  useEffect(
    () => () => {
      if (flashTimerRef.current !== null) window.clearTimeout(flashTimerRef.current);
      if (longPressTimerRef.current !== null) window.clearTimeout(longPressTimerRef.current);
    },
    []
  );

  useEffect(() => {
    if (!book?.id || !savedScrollPositionsRef) return;
    const save = () => writePreference('reader-scroll', savedScrollPositionsRef.current);
    window.addEventListener('pagehide', save);
    return () => {
      window.removeEventListener('pagehide', save);
      save();
    };
  }, [book?.id, savedScrollPositionsRef]);

  // Initialize continuous chapter window when opening a book
  useLayoutEffect(() => {
    if (book) {
      if (initializedBookIdRef.current !== book.id) {
        initializedBookIdRef.current = book.id;
        const startIdx = Math.max(1, Math.min(book.totalChapters, book.currentChapterIndex));
        const nextWindow = buildChapterWindow(startIdx, book.totalChapters);
        loadedIndicesRef.current = nextWindow;
        activeChapterRef.current = startIdx;
        setChapterIndex(startIdx);
        setLoadedIndices(nextWindow);
        setSelectedPara(null);
        setFlashPara(null);
        const savedRatio = savedScrollPositionsRef?.current[`${book.id}:${startIdx}`] ?? 0;
        pendingScrollTargetRef.current = { chapterIndex: startIdx, ratio: savedRatio };
        setScrollRatio(savedRatio);
        setScrolledPastTitle(savedRatio > 0.05);
      }
      if (!prevFocusRef.current && document.activeElement instanceof HTMLElement) {
        prevFocusRef.current = document.activeElement;
      }
      window.requestAnimationFrame(() => {
        layerRef.current?.focus({ preventScroll: true });
      });
      return;
    }
    initializedBookIdRef.current = null;
    setHudOpen(false);
    setDrawer('none');
    setAutoScrollActive(false);
    setAutoScrollPaused(false);
    setAutoScrollDockExpanded(false);
    setSelectedPara(null);
    if (prevFocusRef.current) {
      const el = prevFocusRef.current;
      prevFocusRef.current = null;
      window.requestAnimationFrame(() => {
        if (el.isConnected) el.focus({ preventScroll: true });
      });
    }
  }, [book, savedScrollPositionsRef]);

  const chapters = useMemo(() => {
    if (!book) return [];
    return getChapterScope(book, book.totalChapters, 1);
  }, [book]);

  const chapterMap = useMemo(
    () => new Map(chapters.map((ch) => [ch.index, ch])),
    [chapters]
  );

  const loadedChapters = useMemo(() => {
    if (!book) return [];
    return loadedIndices
      .map((idx) => {
        const ch = chapterMap.get(idx);
        if (!ch) return null;
        return {
          chapter: ch,
          paragraphs: getChapterParagraphs(book, ch),
        };
      })
      .filter((item): item is NonNullable<typeof item> => item !== null);
  }, [book, loadedIndices, chapterMap]);

  const currentChapter = chapterMap.get(chapterIndex) ?? chapters[0];
  const activePaper: PaperThemeId = colorMode === 'dark' ? settings.darkPaper : settings.lightPaper;

  const highlightsByPara = useMemo(() => {
    const map = new Map<string, ReaderHighlight[]>();
    if (!book) return map;
    for (const h of highlights) {
      if (h.bookId !== book.id) continue;
      const key = `${h.chapterIndex}:${h.paragraphIndex}`;
      const list = map.get(key);
      if (list) list.push(h);
      else map.set(key, [h]);
    }
    return map;
  }, [book, highlights]);

  const chapterBookmarked = useMemo(() => {
    if (!book) return false;
    return bookmarks.some((b) => b.bookId === book.id && b.chapterIndex === chapterIndex);
  }, [book, bookmarks, chapterIndex]);

  const triggerParagraphFlash = useCallback((target: ParaTarget) => {
    setFlashPara(target);
    if (flashTimerRef.current !== null) window.clearTimeout(flashTimerRef.current);
    flashTimerRef.current = window.setTimeout(() => {
      flashTimerRef.current = null;
      setFlashPara(null);
    }, 1500);
  }, []);

  // Measure active chapter & within-chapter reading ratio, plus trigger bidirectional seamless streaming
  const syncViewportMetrics = useCallback(
    (persist = false, allowStream = false) => {
      const el = viewportRef.current;
      if (!el || !book) return;

      const indices = loadedIndicesRef.current;
      const maxScroll = Math.max(0, el.scrollHeight - el.clientHeight);
      const scrollTop = el.scrollTop;

      setFadeTop(scrollTop > 6);
      setFadeBottom(maxScroll - scrollTop > 6);

      if (indices.length > 0) {
        const probeY = scrollTop + 56;
        let detected = indices[0];
        for (const idx of indices) {
          const sec = chapterRefs.current[idx];
          if (sec && sec.offsetTop <= probeY) {
            detected = idx;
          } else if (sec) {
            break;
          }
        }

        const activeSec = chapterRefs.current[detected];
        if (detected !== activeChapterRef.current) {
          activeChapterRef.current = detected;
          setChapterIndex(detected);
        }

        if (activeSec) {
          const seamInset = detected !== indices[0] ? 16 : 0;
          const secTop = activeSec.offsetTop + seamInset;
          const secHeight = Math.max(1, activeSec.offsetHeight - seamInset);
          const isLastBookChapter = detected === book.totalChapters;
          const denom = isLastBookChapter
            ? Math.max(1, secHeight - el.clientHeight)
            : secHeight;
          const rawRatio =
            maxScroll <= 1
              ? 1
              : isLastBookChapter && maxScroll - scrollTop <= 2
                ? 1
                : (scrollTop - secTop) / denom;
          const ratio = Math.max(0, Math.min(1, rawRatio));
          setScrollRatio(ratio);
          if (persist && savedScrollPositionsRef) {
            savedScrollPositionsRef.current[`${book.id}:${detected}`] = ratio;
          }
          setScrolledPastTitle(scrollTop > secTop + 56);
        }
      }

      if (!allowStream || indices.length === 0) return;

      const firstIdx = indices[0];
      const lastIdx = indices[indices.length - 1];
      const distBottom = el.scrollHeight - scrollTop - el.clientHeight;

      // Seamlessly append next chapter when approaching bottom
      if (distBottom < STREAM_THRESHOLD_PX && lastIdx < book.totalChapters) {
        let next = [...indices, lastIdx + 1];
        if (next.length > MAX_LOADED_CHAPTERS && firstIdx < activeChapterRef.current - 2) {
          anchorPreserveRef.current = {
            prevScrollHeight: el.scrollHeight,
            prevScrollTop: el.scrollTop,
          };
          next = next.slice(1);
        }
        loadedIndicesRef.current = next;
        setLoadedIndices(next);
        return;
      }

      // Seamlessly prepend previous chapter when approaching top (zero scroll jump!)
      if (scrollTop < STREAM_THRESHOLD_PX && firstIdx > 1) {
        anchorPreserveRef.current = {
          prevScrollHeight: el.scrollHeight,
          prevScrollTop: el.scrollTop,
        };
        let next = [firstIdx - 1, ...indices];
        if (next.length > MAX_LOADED_CHAPTERS && lastIdx > activeChapterRef.current + 2) {
          next = next.slice(0, -1);
        }
        loadedIndicesRef.current = next;
        setLoadedIndices(next);
      }
    },
    [book, savedScrollPositionsRef]
  );

  // Preserve exact visual position on prepend/trim OR execute targeted scroll jumps before paint
  useLayoutEffect(() => {
    if (!book) return;
    const el = viewportRef.current;
    if (!el) return;

    if (anchorPreserveRef.current) {
      const { prevScrollHeight, prevScrollTop } = anchorPreserveRef.current;
      anchorPreserveRef.current = null;
      const delta = el.scrollHeight - prevScrollHeight;
      if (delta !== 0) {
        el.scrollTop = Math.max(0, prevScrollTop + delta);
        lastScrollTopRef.current = el.scrollTop;
      }
      syncViewportMetrics(false, false);
      return;
    }

    const target = pendingScrollTargetRef.current;
    if (target) {
      const sec = chapterRefs.current[target.chapterIndex];
      if (sec) {
        pendingScrollTargetRef.current = null;
        const seamInset = target.chapterIndex !== loadedIndicesRef.current[0] ? 16 : 0;
        const secStart = sec.offsetTop + seamInset;
        let targetTop = secStart;
        if (target.paragraphIndex !== undefined) {
          const paraEl = paraRefs.current[`${target.chapterIndex}:${target.paragraphIndex}`];
          if (paraEl) {
            targetTop = Math.max(0, paraEl.offsetTop - 28);
            triggerParagraphFlash({
              chapterIndex: target.chapterIndex,
              paragraphIndex: target.paragraphIndex,
            });
          }
        } else if (target.ratio !== undefined && target.ratio > 0) {
          const isLastBookChapter = target.chapterIndex === book.totalChapters;
          const span = isLastBookChapter
            ? Math.max(0, sec.offsetHeight - seamInset - el.clientHeight)
            : Math.max(1, sec.offsetHeight - seamInset);
          targetTop = secStart + Math.round(span * target.ratio);
        }

        if (target.smooth) {
          el.scrollTo({ top: targetTop, behavior: 'smooth' });
        } else {
          el.scrollTop = targetTop;
          lastScrollTopRef.current = el.scrollTop;
        }
      }
    }

    syncViewportMetrics(false, false);
  }, [book, loadedIndices, syncViewportMetrics, triggerParagraphFlash]);

  useEffect(() => {
    if (!book) return;
    syncViewportMetrics(false, false);
    const el = viewportRef.current;
    if (!el || typeof ResizeObserver === 'undefined') return;
    const ro = new ResizeObserver(() => syncViewportMetrics(false, false));
    ro.observe(el);
    if (el.firstElementChild) ro.observe(el.firstElementChild);
    return () => ro.disconnect();
  }, [book, settings.fontSize, settings.lineHeight, settings.margin, settings.fontFamily, syncViewportMetrics]);

  const overallPercent = useMemo(() => {
    if (!book || book.totalChapters <= 0) return 0;
    const pct = ((chapterIndex - 1 + scrollRatio) / book.totalChapters) * 100;
    return Math.max(1, Math.min(100, Number(pct.toFixed(1))));
  }, [book, chapterIndex, scrollRatio]);

  useEffect(() => {
    if (!book || !currentChapter) return;
    const timer = window.setTimeout(() => {
      onUpdateReadingProgress(book.id, currentChapter.index, currentChapter.title, Math.round(overallPercent));
    }, 320);
    return () => window.clearTimeout(timer);
  }, [book, currentChapter, overallPercent, onUpdateReadingProgress]);

  const jumpToChapter = useCallback(
    (nextIndex: number, targetRatio = 0, paragraphIndex?: number) => {
      if (!book) return;
      const clamped = Math.max(1, Math.min(book.totalChapters, nextIndex));
      setSelectedPara(null);
      anchorPreserveRef.current = null;

      if (loadedIndicesRef.current.includes(clamped)) {
        const el = viewportRef.current;
        const sec = chapterRefs.current[clamped];
        if (el && sec) {
          const seamInset = clamped !== loadedIndicesRef.current[0] ? 16 : 0;
          const secStart = sec.offsetTop + seamInset;
          let targetTop = secStart;
          if (paragraphIndex !== undefined) {
            const paraEl = paraRefs.current[`${clamped}:${paragraphIndex}`];
            if (paraEl) {
              targetTop = Math.max(0, paraEl.offsetTop - 28);
              triggerParagraphFlash({ chapterIndex: clamped, paragraphIndex });
            }
          } else if (targetRatio > 0) {
            const span =
              clamped === book.totalChapters
                ? Math.max(0, sec.offsetHeight - seamInset - el.clientHeight)
                : Math.max(1, sec.offsetHeight - seamInset);
            targetTop = secStart + Math.round(span * targetRatio);
          }
          el.scrollTo({ top: targetTop, behavior: 'smooth' });
          activeChapterRef.current = clamped;
          setChapterIndex(clamped);
          return;
        }
      }

      const nextWindow = buildChapterWindow(clamped, book.totalChapters);
      pendingScrollTargetRef.current = {
        chapterIndex: clamped,
        ratio: targetRatio,
        paragraphIndex,
      };
      loadedIndicesRef.current = nextWindow;
      activeChapterRef.current = clamped;
      setChapterIndex(clamped);
      setLoadedIndices(nextWindow);
    },
    [book, triggerParagraphFlash]
  );

  // Continuous Adjustable-Speed Auto-Scroll Engine (glides seamlessly across chapters with zero pause!)
  useEffect(() => {
    if (!book || !autoScrollActive || autoScrollPaused || drawer !== 'none' || inert) return;
    let rafId = 0;
    let lastTime = performance.now();
    autoScrollFracRef.current = 0;

    const tick = (now: number) => {
      const dt = Math.min(64, Math.max(0, now - lastTime));
      lastTime = now;

      const el = viewportRef.current;
      if (el && now >= manualHoldUntilRef.current) {
        const maxScroll = Math.max(0, el.scrollHeight - el.clientHeight);
        const lastLoaded = loadedIndicesRef.current[loadedIndicesRef.current.length - 1] ?? 1;
        if (maxScroll <= 1 || el.scrollTop >= maxScroll - 1) {
          if (lastLoaded >= book.totalChapters) {
            setAutoScrollPaused(true);
            onShowToast('已读至最新章');
            return;
          }
          // Trigger stream append if somehow right at boundary before scroll event fired
          syncViewportMetrics(true, true);
        } else {
          const pxPerSec = getAutoScrollPxPerSec(settings.autoScrollSpeed);
          autoScrollFracRef.current += (dt / 1000) * pxPerSec;
          const stepPx = Math.floor(autoScrollFracRef.current);
          if (stepPx >= 1) {
            autoScrollFracRef.current -= stepPx;
            el.scrollTop = Math.min(maxScroll, el.scrollTop + stepPx);
          }
        }
      }
      rafId = window.requestAnimationFrame(tick);
    };

    rafId = window.requestAnimationFrame(tick);
    return () => window.cancelAnimationFrame(rafId);
  }, [
    book,
    autoScrollActive,
    autoScrollPaused,
    drawer,
    inert,
    settings.autoScrollSpeed,
    syncViewportMetrics,
    onShowToast,
  ]);

  useLayoutEffect(() => {
    if (!book) return;
    backActionRef.current = () => {
      if (drawer !== 'none') {
        if (subsheetBackRef.current?.()) return true;
        setDrawer('none');
        return true;
      }
      if (selectedPara !== null) {
        setSelectedPara(null);
        return true;
      }
      if (autoScrollActive) {
        setAutoScrollActive(false);
        setAutoScrollPaused(false);
        setAutoScrollDockExpanded(false);
        return true;
      }
      if (hudOpen) {
        setHudOpen(false);
        return true;
      }
      return false;
    };
    return () => {
      backActionRef.current = null;
    };
  }, [book, drawer, selectedPara, autoScrollActive, hudOpen, backActionRef]);

  useEffect(() => {
    if (!book || inert || drawer !== 'none') return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (
        e.target instanceof HTMLInputElement ||
        e.target instanceof HTMLTextAreaElement ||
        e.target instanceof HTMLButtonElement ||
        (e.target instanceof HTMLElement && e.target.getAttribute('role') === 'slider')
      ) {
        return;
      }
      const el = viewportRef.current;
      if (!el) return;
      if (e.key === ' ' && !e.shiftKey) {
        e.preventDefault();
        if (autoScrollActive) {
          setAutoScrollPaused((p) => !p);
        } else {
          el.scrollBy({ top: Math.round(el.clientHeight * 0.82), behavior: 'smooth' });
        }
      } else if (e.key === ' ' && e.shiftKey) {
        e.preventDefault();
        el.scrollBy({ top: -Math.round(el.clientHeight * 0.82), behavior: 'smooth' });
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [book, inert, drawer, autoScrollActive]);

  if (!book || !currentChapter) return null;

  const canPrevChapter = chapterIndex > 1;
  const canNextChapter = chapterIndex < book.totalChapters;

  const getCurrentVisibleParagraph = (): ParaTarget => {
    const el = viewportRef.current;
    const loaded = loadedChapters.find((item) => item.chapter.index === chapterIndex);
    if (!el || !loaded) return { chapterIndex, paragraphIndex: 0 };
    const targetY = el.scrollTop + 44;
    for (let i = 0; i < loaded.paragraphs.length; i += 1) {
      const p = paraRefs.current[`${chapterIndex}:${i}`];
      if (p && p.offsetTop + p.offsetHeight >= targetY) {
        return { chapterIndex, paragraphIndex: i };
      }
    }
    return { chapterIndex, paragraphIndex: 0 };
  };

  const handleToggleCurrentBookmark = (target?: ParaTarget) => {
    const resolved = target ?? getCurrentVisibleParagraph();
    const chap = chapterMap.get(resolved.chapterIndex) ?? currentChapter;
    const paras = getChapterParagraphs(book, chap);
    const excerpt = paras[resolved.paragraphIndex] ?? chap.title;
    onToggleBookmark({
      bookId: book.id,
      chapterIndex: chap.index,
      chapterTitle: chap.title,
      paragraphIndex: resolved.paragraphIndex,
      excerpt,
      scrollRatio,
    });
  };

  const handleStartAutoScroll = () => {
    setHudOpen(false);
    setDrawer('none');
    setSelectedPara(null);
    setAutoScrollActive(true);
    setAutoScrollPaused(false);
    setAutoScrollDockExpanded(true);
  };

  const handleStopAutoScroll = () => {
    setAutoScrollActive(false);
    setAutoScrollPaused(false);
    setAutoScrollDockExpanded(false);
  };

  const handleSelectPaper = (paperId: PaperThemeId) => {
    const spec = PAPER_THEMES.find((t) => t.id === paperId);
    if (!spec) return;
    if (spec.tone === 'dark') {
      onChangeSettings({ darkPaper: paperId });
      if (colorMode !== 'dark') onChangeColorMode('dark');
    } else {
      onChangeSettings({ lightPaper: paperId });
      if (colorMode !== 'light') onChangeColorMode('light');
    }
  };

  const handleViewportScroll = () => {
    const el = viewportRef.current;
    if (!el) return;
    const delta = Math.abs(el.scrollTop - lastScrollTopRef.current);
    lastScrollTopRef.current = el.scrollTop;
    syncViewportMetrics(true, true);
    if (hudOpen && !autoScrollActive && delta > 14) {
      setHudOpen(false);
    }
  };

  const clearLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const captureBrowserSelection = () => {
    const sel = window.getSelection?.();
    if (!sel || sel.isCollapsed || sel.rangeCount === 0) return false;
    const rawText = sel.toString().trim();
    if (!rawText) return false;
    const range = sel.getRangeAt(0);
    const startNode =
      range.startContainer.nodeType === Node.ELEMENT_NODE
        ? (range.startContainer as Element)
        : range.startContainer.parentElement;
    const paraEl = startNode?.closest<HTMLParagraphElement>('.reader-para');
    if (!paraEl) return false;
    const chapIdx = Number(paraEl.dataset.chapterIndex);
    const paraIdx = Number(paraEl.dataset.paraIndex);
    if (!Number.isInteger(chapIdx) || !Number.isInteger(paraIdx)) return false;

    const fullText = paraEl.textContent ?? '';
    const preRange = document.createRange();
    preRange.selectNodeContents(paraEl);
    preRange.setEnd(range.startContainer, range.startOffset);
    const startOffset = Math.max(0, Math.min(fullText.length, preRange.toString().length));
    const endOffset = Math.max(
      startOffset + 1,
      Math.min(fullText.length, startOffset + range.toString().length)
    );
    const exactText = fullText.slice(startOffset, endOffset).trim() || rawText;

    setHudOpen(false);
    setSelectedPara({
      chapterIndex: chapIdx,
      paragraphIndex: paraIdx,
      text: exactText,
      startOffset,
      endOffset,
      wholeParagraph: false,
    });
    return true;
  };

  const handleCanvasPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (autoScrollActive) {
      manualHoldUntilRef.current = performance.now() + 900;
    }
    if (e.pointerType === 'mouse' && e.button !== 0) return;
    longPressFiredRef.current = false;
    clearLongPress();
    pointerStartRef.current = { x: e.clientX, y: e.clientY, time: performance.now() };

    const paraEl = (e.target as HTMLElement).closest<HTMLParagraphElement>('.reader-para');
    if (paraEl) {
      const chapIdx = Number(paraEl.dataset.chapterIndex);
      const paraIdx = Number(paraEl.dataset.paraIndex);
      const text = paraEl.textContent ?? '';
      if (Number.isInteger(chapIdx) && Number.isInteger(paraIdx) && text) {
        longPressTimerRef.current = window.setTimeout(() => {
          longPressTimerRef.current = null;
          const sel = window.getSelection?.();
          if (sel && !sel.isCollapsed) return;
          longPressFiredRef.current = true;
          setHudOpen(false);
          setSelectedPara({
            chapterIndex: chapIdx,
            paragraphIndex: paraIdx,
            text,
            startOffset: 0,
            endOffset: text.length,
            wholeParagraph: true,
          });
        }, 420);
      }
    }
  };

  const handleCanvasPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const start = pointerStartRef.current;
    if (start && Math.hypot(e.clientX - start.x, e.clientY - start.y) > 8) {
      clearLongPress();
    }
  };

  const handleCanvasPointerUp = () => {
    clearLongPress();
    window.requestAnimationFrame(() => {
      captureBrowserSelection();
    });
  };

  const handleCanvasWheel = () => {
    clearLongPress();
    if (autoScrollActive) {
      manualHoldUntilRef.current = performance.now() + 950;
    }
  };

  const handleCanvasClick = (e: React.MouseEvent<HTMLDivElement>) => {
    if (longPressFiredRef.current) {
      longPressFiredRef.current = false;
      return;
    }
    if (e.detail > 1) return;
    if ((e.target as HTMLElement).closest('button, a, input, [role="slider"], .reader-text-highlight')) {
      return;
    }
    const start = pointerStartRef.current;
    pointerStartRef.current = null;
    if (start) {
      const dist = Math.hypot(e.clientX - start.x, e.clientY - start.y);
      if (dist > 8) return;
    }
    const selection = window.getSelection?.();
    if (selection && !selection.isCollapsed) return;

    if (selectedPara !== null) {
      setSelectedPara(null);
      return;
    }

    if (autoScrollActive) {
      setAutoScrollDockExpanded((v) => !v);
      return;
    }

    setHudOpen((v) => !v);
  };

  const handleScrubChapter = (pct: number) => {
    const el = viewportRef.current;
    const sec = chapterRefs.current[chapterIndex];
    if (!el || !sec) return;
    const isLastBookChapter = chapterIndex === book.totalChapters;
    const span = isLastBookChapter
      ? Math.max(0, sec.offsetHeight - el.clientHeight)
      : Math.max(0, sec.offsetHeight - 40);
    const targetTop = sec.offsetTop + Math.round((pct / 100) * span);
    lastScrollTopRef.current = targetTop;
    el.scrollTop = targetTop;
    syncViewportMetrics(true, true);
  };

  const adjustAutoScrollSpeed = (delta: number) => {
    const next = Number(
      Math.max(0.4, Math.min(3.0, settings.autoScrollSpeed + delta)).toFixed(1)
    );
    onChangeSettings({ autoScrollSpeed: next });
  };

  const dimOpacity = Number(((100 - settings.brightness) / 145).toFixed(3));
  const selectedChapItem = selectedPara
    ? chapterMap.get(selectedPara.chapterIndex) ?? currentChapter
    : undefined;
  const selectedParaText = selectedPara?.text;
  const selectedParaHighlighted = (() => {
    if (!selectedPara) return false;
    const list = highlightsByPara.get(`${selectedPara.chapterIndex}:${selectedPara.paragraphIndex}`);
    if (!list?.length) return false;
    return list.some((h) => {
      const hStart = h.startOffset ?? 0;
      const hEnd = h.endOffset ?? Number.MAX_SAFE_INTEGER;
      return hStart < selectedPara.endOffset && selectedPara.startOffset < hEnd;
    });
  })();

  const screenClassName = [
    'reader-screen',
    hudOpen && drawer === 'none' ? 'is-hud-open' : '',
    autoScrollActive && autoScrollDockExpanded && drawer === 'none' ? 'is-autoscroll-dock' : '',
  ]
    .filter(Boolean)
    .join(' ');

  return (
    <div
      ref={layerRef}
      tabIndex={-1}
      inert={inert}
      className={screenClassName}
      data-paper={activePaper}
      data-font={settings.fontFamily}
      data-margin={settings.margin}
      data-indent={String(settings.indent)}
      style={{
        '--reader-font-size': `${settings.fontSize}px`,
        '--reader-line-height': settings.lineHeight,
        '--reader-dim': dimOpacity,
      }}
      role="dialog"
      aria-modal="true"
      aria-label={book.title}
    >
      {/* Pure Matte Reading Canvas (Edge-to-Edge, 0 Glass, 0 Blur) */}
      <div className="reader-safe-top" aria-hidden="true" />

      <div
        className={`reader-running-head ${scrolledPastTitle ? 'is-visible' : ''}`}
        aria-hidden="true"
      >
        <span className="reader-running-head__title">{currentChapter.title}</span>
        {chapterBookmarked && (
          <span className="reader-running-head__marks">
            <BookmarkIcon size={11} filled />
          </span>
        )}
      </div>

      <div
        ref={viewportRef}
        className={[
          'reader-scroll-viewport',
          fadeTop ? 'has-fade-top' : '',
          fadeBottom ? 'has-fade-bottom' : '',
        ]
          .filter(Boolean)
          .join(' ')}
        inert={drawer !== 'none'}
        onScroll={handleViewportScroll}
        onPointerDown={handleCanvasPointerDown}
        onPointerMove={handleCanvasPointerMove}
        onPointerUp={handleCanvasPointerUp}
        onPointerCancel={clearLongPress}
        onWheel={handleCanvasWheel}
        onClick={handleCanvasClick}
      >
        <div className="reader-stream">
          {loadedChapters.map(({ chapter, paragraphs }, secIdx) => (
            <article
              key={chapter.index}
              ref={(el) => {
                chapterRefs.current[chapter.index] = el;
              }}
              data-chapter-index={chapter.index}
              className={`reader-chapter-section ${secIdx > 0 ? 'has-seam' : ''}`}
              aria-labelledby={`reader-chap-heading-${chapter.index}`}
            >
              <header className="reader-chapter-head">
                <h1
                  id={`reader-chap-heading-${chapter.index}`}
                  className="reader-chapter-title"
                >
                  {chapter.title}
                </h1>
              </header>

              <div className="reader-prose">
                {!paragraphs.length && <p>这一章没有可读正文。</p>}
                {paragraphs.map((para, pIdx) => {
                  const pKey = `${chapter.index}:${pIdx}`;
                  const paraHighlights = highlightsByPara.get(pKey) ?? [];
                  const isSelected =
                    selectedPara?.wholeParagraph &&
                    selectedPara.chapterIndex === chapter.index &&
                    selectedPara.paragraphIndex === pIdx;
                  const isFlashing =
                    flashPara?.chapterIndex === chapter.index &&
                    flashPara.paragraphIndex === pIdx;
                  return (
                    <p
                      key={pKey}
                      ref={(el) => {
                        paraRefs.current[pKey] = el;
                      }}
                      data-chapter-index={chapter.index}
                      data-para-index={pIdx}
                      className={[
                        'reader-para',
                        isSelected ? 'is-selected-para' : '',
                        isFlashing ? 'is-search-flash' : '',
                      ]
                        .filter(Boolean)
                        .join(' ')}
                      onDoubleClick={(e) => {
                        e.stopPropagation();
                        window.getSelection?.()?.removeAllRanges();
                        setHudOpen(false);
                        setSelectedPara((prev) =>
                          prev?.wholeParagraph &&
                          prev.chapterIndex === chapter.index &&
                          prev.paragraphIndex === pIdx
                            ? null
                            : {
                                chapterIndex: chapter.index,
                                paragraphIndex: pIdx,
                                text: para,
                                startOffset: 0,
                                endOffset: para.length,
                                wholeParagraph: true,
                              }
                        );
                      }}
                    >
                      {renderParagraphContent(para, paraHighlights, (hl) => {
                        setHudOpen(false);
                        setSelectedPara({
                          chapterIndex: hl.chapterIndex,
                          paragraphIndex: hl.paragraphIndex,
                          text: hl.text,
                          startOffset: hl.startOffset ?? 0,
                          endOffset: hl.endOffset ?? para.length,
                          wholeParagraph: false,
                        });
                      })}
                    </p>
                  );
                })}
              </div>
            </article>
          ))}
        </div>
      </div>

      {/* Bottom Anchored Status Bar (Flush to bottom edge above Home Pill) */}
      <footer className="reader-bottom-status num-tabular" aria-live="off">
        <span className="reader-bottom-status__left">
          第 {currentChapter.index} / {book.totalChapters} 章
        </span>
        <span className="reader-bottom-status__right">
          {autoScrollActive ? (
            <span className="reader-bottom-status__auto">
              <span
                className={`reader-flow-dot ${!autoScrollPaused ? 'is-running' : ''}`}
                aria-hidden="true"
              />
              <span>{settings.autoScrollSpeed.toFixed(1)}x</span>
            </span>
          ) : (
            <span>{overallPercent.toFixed(0)}%</span>
          )}
        </span>
      </footer>

      {/* ====================================================================
          FLOATING NATURAL LIQUID GLASS TOP DUAL ISLANDS (Pure lg-surface dock)
          ==================================================================== */}
      <header
        className={`reader-hud-top ${hudOpen && drawer === 'none' ? 'is-open' : ''}`}
        aria-hidden={!hudOpen || drawer !== 'none'}
        inert={!hudOpen || drawer !== 'none'}
      >
        <div className="reader-top-island reader-top-island--title lg-surface lg-live lg-lens lg-lens--dock">
          <button
            type="button"
            className="reader-top-circle-btn"
            onClick={onClose}
            aria-label="返回书架"
          >
            <ChevronLeftIcon size={19} />
          </button>
          <button
            type="button"
            className="reader-top-title-btn"
            onClick={() => {
              setHudOpen(false);
              setDrawer('toc');
            }}
            aria-label={`打开《${book.title}》目录`}
          >
            <span>{book.title}</span>
          </button>
        </div>

        <div className="reader-top-island reader-top-island--actions lg-surface lg-live lg-lens lg-lens--dock">
          <button
            type="button"
            className="reader-top-circle-btn"
            onClick={() => {
              setHudOpen(false);
              setDrawer('search');
            }}
            aria-label="书内搜索"
          >
            <SearchIcon size={16} />
          </button>
          <button
            type="button"
            className={`reader-top-circle-btn ${chapterBookmarked ? 'lg-state' : ''}`}
            aria-pressed={chapterBookmarked}
            onClick={() => handleToggleCurrentBookmark()}
            aria-label={chapterBookmarked ? '取消书签' : '添加书签'}
          >
            <BookmarkIcon size={16} filled={chapterBookmarked} />
          </button>
          <button
            type="button"
            className="reader-top-circle-btn"
            onClick={() => {
              setHudOpen(false);
              onOpenAiAssistant();
            }}
            aria-label="AI 助手"
          >
            <AgentSparkIcon size={17} />
          </button>
        </div>
      </header>

      {/* ====================================================================
          FLOATING NATURAL LIQUID GLASS BOTTOM CONSOLE (Exact .surface-card)
          ==================================================================== */}
      <section
        className={`reader-hud-bottom surface-card ${
          hudOpen && drawer === 'none' ? 'is-open' : ''
        }`}
        aria-label="阅读器控制栏"
        aria-hidden={!hudOpen || drawer !== 'none'}
        inert={!hudOpen || drawer !== 'none'}
      >
        <div className="reader-console-meta">
          <span className="reader-console-meta__chap">{currentChapter.title}</span>
          <span className="reader-console-meta__pct num-tabular">
            {Math.round(scrollRatio * 100)}%
          </span>
        </div>

        <div className="reader-console-scrubber">
          <button
            type="button"
            className="ghost-icon-btn"
            disabled={!canPrevChapter}
            onClick={() => jumpToChapter(chapterIndex - 1, 0)}
            aria-label="上一章"
          >
            <ChevronLeftIcon size={16} />
          </button>

          <div className="reader-slider-wrap">
            <OpticalSlider
              value={Math.round(scrollRatio * 100)}
              min={0}
              max={100}
              step={1}
              ariaLabel="本章阅读进度"
              ariaValueText={`${Math.round(scrollRatio * 100)}%`}
              onChange={handleScrubChapter}
            />
          </div>

          <button
            type="button"
            className="ghost-icon-btn"
            disabled={!canNextChapter}
            onClick={() => jumpToChapter(chapterIndex + 1, 0)}
            aria-label="下一章"
          >
            <ChevronRightIcon size={16} />
          </button>
        </div>

        <div className="reader-console-actions">
          <button
            type="button"
            className="reader-console-btn"
            onClick={() => {
              setHudOpen(false);
              setDrawer('toc');
            }}
          >
            <TocIcon size={17} />
            <span>目录</span>
          </button>

          <button
            type="button"
            className={`reader-console-btn ${autoScrollActive ? 'is-active lg-state' : ''}`}
            onClick={handleStartAutoScroll}
          >
            <AutoScrollIcon size={17} />
            <span>滚动</span>
          </button>

          <button
            type="button"
            className="reader-console-btn"
            onClick={() => {
              setHudOpen(false);
              setDrawer('typography');
            }}
          >
            <TypographyIcon size={17} />
            <span>排版</span>
          </button>

          <button
            type="button"
            className="reader-console-btn"
            onClick={() => {
              handleStopAutoScroll();
              setHudOpen(false);
              onStartListening(book.id, currentChapter.index);
            }}
          >
            <HeadphonesIcon size={17} filled={book.hasMultiVoice} />
            <span>听书</span>
          </button>

          <button
            type="button"
            className="reader-console-btn"
            onClick={() => onChangeColorMode(colorMode === 'dark' ? 'light' : 'dark')}
            aria-label={colorMode === 'dark' ? '日间' : '夜间'}
          >
            {colorMode === 'dark' ? <SunIcon size={17} /> : <MoonIcon size={17} />}
            <span>{colorMode === 'dark' ? '日间' : '夜间'}</span>
          </button>
        </div>
      </section>

      {/* ====================================================================
          AUTO-SCROLL COMPACT FLOATING GLASS DOCK & COLLAPSIBLE CRYSTAL PILL
          ==================================================================== */}
      {autoScrollActive && drawer === 'none' && autoScrollDockExpanded && (
        <section
          className="reader-autoscroll-dock surface-card"
          aria-label="自动滚动"
        >
          <div className="reader-autoscroll-head">
            <div className="reader-autoscroll-head__title">
              <button
                type="button"
                className={`reader-autoscroll-play-circle ${autoScrollPaused ? 'lg-state' : 'lg-action'}`}
                onClick={() => setAutoScrollPaused((p) => !p)}
                aria-label={autoScrollPaused ? '继续滚动' : '暂停滚动'}
              >
                {autoScrollPaused ? <PlayIcon size={13} /> : <PauseIcon size={13} />}
              </button>
              <span className="reader-autoscroll-speed num-tabular">
                {settings.autoScrollSpeed.toFixed(1)}x
              </span>
            </div>
            <div className="reader-autoscroll-head__actions">
              <button
                type="button"
                className="ghost-icon-btn"
                onClick={() => setAutoScrollDockExpanded(false)}
                aria-label="收起为悬浮胶囊"
              >
                <ChevronDownIcon size={17} />
              </button>
              <button
                type="button"
                className="ghost-icon-btn"
                onClick={handleStopAutoScroll}
                aria-label="退出自动滚动"
              >
                <CloseIcon size={15} />
              </button>
            </div>
          </div>

          <div className="reader-autoscroll-slider-row">
            <button
              type="button"
              className="ghost-icon-btn"
              disabled={settings.autoScrollSpeed <= 0.4}
              onClick={() => adjustAutoScrollSpeed(-0.1)}
              aria-label="减慢速度"
            >
              <MinusIcon size={15} />
            </button>

            <div className="reader-slider-wrap">
              <OpticalSlider
                value={settings.autoScrollSpeed}
                min={0.4}
                max={3.0}
                step={0.1}
                ariaLabel="自动滚动速度"
                ariaValueText={`${settings.autoScrollSpeed.toFixed(1)}x`}
                onChange={(autoScrollSpeed) => onChangeSettings({ autoScrollSpeed })}
              />
            </div>

            <button
              type="button"
              className="ghost-icon-btn"
              disabled={settings.autoScrollSpeed >= 3.0}
              onClick={() => adjustAutoScrollSpeed(0.1)}
              aria-label="加快速度"
            >
              <PlusIcon size={15} />
            </button>
          </div>
        </section>
      )}

      {autoScrollActive && drawer === 'none' && !autoScrollDockExpanded && (
        <div
          className="reader-autoscroll-pill lg-surface lg-live lg-lens lg-lens--dock"
          role="region"
          aria-label="自动滚动"
        >
          <button
            type="button"
            className={`reader-autoscroll-pill__play ${autoScrollPaused ? 'lg-state' : 'lg-action'}`}
            onClick={() => setAutoScrollPaused((p) => !p)}
            aria-label={autoScrollPaused ? '继续滚动' : '暂停滚动'}
          >
            {autoScrollPaused ? <PlayIcon size={13} /> : <PauseIcon size={13} />}
          </button>
          <button
            type="button"
            className="reader-autoscroll-pill__speed num-tabular"
            onClick={() => setAutoScrollDockExpanded(true)}
            aria-label="调节滚动速度"
          >
            <span>{settings.autoScrollSpeed.toFixed(1)}x</span>
          </button>
          <button
            type="button"
            className="reader-autoscroll-pill__close"
            onClick={handleStopAutoScroll}
            aria-label="退出自动滚动"
          >
            <CloseIcon size={12} />
          </button>
        </div>
      )}

      {/* ====================================================================
          PARAGRAPH CONTEXTUAL FLOATING GLASS ACTION BAR (Pure lg-surface dock)
          ==================================================================== */}
      {selectedPara !== null && selectedParaText && selectedChapItem && drawer === 'none' && (
        <div
          className="reader-selection-bar lg-surface lg-live lg-lens lg-lens--dock"
          role="toolbar"
          aria-label="段落操作"
          onMouseDown={(e) => e.preventDefault()}
        >
          <button
            type="button"
            className="reader-selection-btn lg-action"
            onClick={() => {
              const snippet = selectedParaText.slice(0, 48);
              window.getSelection?.()?.removeAllRanges();
              setSelectedPara(null);
              onOpenAiAssistant(`解释《${book.title}》${selectedChapItem.title}这段情节：「${snippet}」`);
            }}
          >
            <AgentSparkIcon size={13} />
            <span>问 AI</span>
          </button>
          <button
            type="button"
            className={`reader-selection-btn ${selectedParaHighlighted ? 'lg-state' : ''}`}
            aria-pressed={selectedParaHighlighted}
            onClick={() => {
              onToggleHighlight({
                bookId: book.id,
                chapterIndex: selectedChapItem.index,
                chapterTitle: selectedChapItem.title,
                paragraphIndex: selectedPara.paragraphIndex,
                text: selectedParaText,
                startOffset: selectedPara.startOffset,
                endOffset: selectedPara.endOffset,
              });
              window.getSelection?.()?.removeAllRanges();
              setSelectedPara(null);
            }}
          >
            <HighlighterIcon size={13} />
            <span>{selectedParaHighlighted ? '取消' : '划线'}</span>
          </button>
          <button
            type="button"
            className="reader-selection-btn"
            onClick={() => {
              handleToggleCurrentBookmark(selectedPara);
              window.getSelection?.()?.removeAllRanges();
              setSelectedPara(null);
            }}
          >
            <BookmarkIcon size={13} />
            <span>书签</span>
          </button>
          <button
            type="button"
            className="reader-selection-btn"
            onClick={() => {
              void navigator.clipboard?.writeText(selectedParaText).catch(() => undefined);
              onShowToast('已复制');
              window.getSelection?.()?.removeAllRanges();
              setSelectedPara(null);
            }}
          >
            <CopyIcon size={13} />
            <span>复制</span>
          </button>
        </div>
      )}

      {/* ====================================================================
          NATURAL LIQUID GLASS BOTTOM SUB-SHEETS (TOC / Typography / Search)
          ==================================================================== */}
      <ReaderSubSheets
        drawer={drawer}
        backActionRef={subsheetBackRef}
        book={book}
        chapters={chapters}
        currentChapterIndex={currentChapter.index}
        colorMode={colorMode}
        activePaper={activePaper}
        settings={settings}
        bookmarks={bookmarks}
        highlights={highlights}
        onClose={() => setDrawer('none')}
        onSelectChapter={jumpToChapter}
        onSelectPaper={handleSelectPaper}
        onChangeSettings={onChangeSettings}
        onResetTypography={onResetTypography}
        onRemoveBookmark={onRemoveBookmark}
        onRemoveHighlight={onRemoveHighlight}
        onAskAiPassage={(chapTitle, excerpt) =>
          onOpenAiAssistant(`解释《${book.title}》${chapTitle}这段内容：「${excerpt.slice(0, 48)}」`)
        }
      />

      {settings.brightness < 100 && <div className="reader-brightness-veil" aria-hidden="true" />}
    </div>
  );
};
