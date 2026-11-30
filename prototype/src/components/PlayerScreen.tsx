import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import type { BookItem, ChapterItem, DialogueCue } from '../data/mockData';
import { formatTime } from '../data/mockData';
import { animateSheetDismiss, useSheetDrag, type SheetSnapMode } from './useSheetDrag';
import { useVoiceAudition } from './useVoiceAudition';
import {
  AgentSparkIcon,
  BookCover,
  CastUsersIcon,
  ChevronDownIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  CloseIcon,
  Forward15Icon,
  LockIcon,
  PauseIcon,
  PlayIcon,
  QueueIcon,
  RefreshIcon,
  Rewind15Icon,
  SkipNextIcon,
  SkipPrevIcon,
  TimerIcon,
  UnlockIcon,
  VolumeIcon,
  WaveBars,
} from './Icons';

export type PlayerDrawer = 'none' | 'cast' | 'queue' | 'speed' | 'timer';

interface PlayerScreenProps {
  book: BookItem;
  currentChapter?: ChapterItem;
  activeCue?: DialogueCue;
  isPlaying: boolean;
  currentTimeSec: number;
  speed: number;
  sleepTimer: string;
  drawer: PlayerDrawer;
  backActionRef?: React.RefObject<(() => boolean) | null>;
  returnToReader?: boolean;
  onChangeDrawer: (drawer: PlayerDrawer) => void;
  onClose: () => void;
  onTogglePlay: () => void;
  onSeek: (sec: number) => void;
  onSkip: (deltaSec: number) => void;
  onChangeChapter: (chapterIndex: number, autoPlay?: boolean) => void;
  onChangeSpeed: (speed: number) => void;
  onChangeSleepTimer: (timer: string) => void;
  onOpenAgentTune: (prompt?: string) => void;
  onToggleLockCast: (bookId: string, charId: string) => void;
  onSwapCharacterVoice: (bookId: string, charId: string, voiceId: string) => void;
  onRetryChapter: (bookId: string, chapterIndex: number) => void;
}

const SPEEDS = [0.8, 1.0, 1.2, 1.5, 1.8];
const TIMERS = ['关闭', '15 分钟', '30 分钟', '播完本章'];
const TIMER_PILL_LABELS: Record<string, string> = {
  关闭: '定时',
  '15 分钟': '15分',
  '30 分钟': '30分',
  播完本章: '章末',
};

export const PlayerScreen: React.FC<PlayerScreenProps> = ({
  book,
  currentChapter,
  activeCue,
  isPlaying,
  currentTimeSec,
  speed,
  sleepTimer,
  drawer,
  backActionRef,
  returnToReader = false,
  onChangeDrawer,
  onClose,
  onTogglePlay,
  onSeek,
  onSkip,
  onChangeChapter,
  onChangeSpeed,
  onChangeSleepTimer,
  onOpenAgentTune,
  onToggleLockCast,
  onSwapCharacterVoice,
  onRetryChapter,
}) => {
  const [selectedCharId, setSelectedCharId] = useState<string | null>(null);
  const { auditioningId, triggerAudition, stopAudition } = useVoiceAudition();
  const trackRef = useRef<HTMLDivElement>(null);
  const scriptStageRef = useRef<HTMLDivElement>(null);
  const castTabsRef = useRef<HTMLDivElement>(null);
  const castTabBtnRefs = useRef<Record<string, HTMLButtonElement | null>>({});
  const castTabsDragRef = useRef<{
    active: boolean;
    startX: number;
    startScrollLeft: number;
    dragged: boolean;
  }>({ active: false, startX: 0, startScrollLeft: 0, dragged: false });
  const suppressCastTabClickRef = useRef(false);
  const activeCueElRef = useRef<HTMLDivElement>(null);
  const scrimRef = useRef<HTMLDivElement>(null);
  const subsheetRef = useRef<HTMLDivElement>(null);
  const closingRef = useRef<Animation | null>(null);
  const drawerPrevFocusRef = useRef<HTMLElement | null>(null);
  const draggingPointerIdRef = useRef<number | null>(null);
  const [drawerExpanded, setDrawerExpanded] = useState(false);
  const [scriptFadeTop, setScriptFadeTop] = useState(false);
  const [scriptFadeBottom, setScriptFadeBottom] = useState(false);
  const [castTabsFadeLeft, setCastTabsFadeLeft] = useState(false);
  const [castTabsFadeRight, setCastTabsFadeRight] = useState(false);
  const [isDraggingCastTabs, setIsDraggingCastTabs] = useState(false);

  const syncCastTabsFade = useCallback(() => {
    const el = castTabsRef.current;
    if (!el) return;
    setCastTabsFadeLeft(el.scrollLeft > 4);
    setCastTabsFadeRight(el.scrollWidth - el.scrollLeft - el.clientWidth > 4);
  }, []);

  useEffect(() => {
    if (drawer !== 'cast') {
      stopAudition();
      return;
    }
    syncCastTabsFade();
    const rafId = window.requestAnimationFrame(syncCastTabsFade);
    const el = castTabsRef.current;
    if (!el) {
      return () => window.cancelAnimationFrame(rafId);
    }
    const onWheel = (e: WheelEvent) => {
      if (el.scrollWidth <= el.clientWidth + 1) return;
      if (Math.abs(e.deltaY) > Math.abs(e.deltaX)) {
        e.preventDefault();
        el.scrollLeft += e.deltaY;
        syncCastTabsFade();
      }
    };
    el.addEventListener('wheel', onWheel, { passive: false });
    const ro = typeof ResizeObserver !== 'undefined' ? new ResizeObserver(syncCastTabsFade) : null;
    ro?.observe(el);
    return () => {
      window.cancelAnimationFrame(rafId);
      el.removeEventListener('wheel', onWheel);
      ro?.disconnect();
    };
  }, [drawer, book.id, book.cast.length, syncCastTabsFade, stopAudition]);

  const handleCastTabsPointerDown = useCallback((e: React.PointerEvent<HTMLDivElement>) => {
    if (e.pointerType !== 'mouse' || e.button !== 0) return;
    const el = castTabsRef.current;
    if (!el || el.scrollWidth <= el.clientWidth + 1) return;
    castTabsDragRef.current = {
      active: true,
      startX: e.clientX,
      startScrollLeft: el.scrollLeft,
      dragged: false,
    };
    suppressCastTabClickRef.current = false;

    const onMove = (ev: PointerEvent) => {
      const state = castTabsDragRef.current;
      if (!state.active) return;
      const dx = ev.clientX - state.startX;
      if (!state.dragged && Math.abs(dx) > 5) {
        state.dragged = true;
        suppressCastTabClickRef.current = true;
        setIsDraggingCastTabs(true);
      }
      if (state.dragged) {
        el.scrollLeft = state.startScrollLeft - dx;
        syncCastTabsFade();
      }
    };

    const onUp = () => {
      const wasDragged = castTabsDragRef.current.dragged;
      castTabsDragRef.current.active = false;
      castTabsDragRef.current.dragged = false;
      setIsDraggingCastTabs(false);
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      window.removeEventListener('pointercancel', onUp);
      if (wasDragged) {
        window.requestAnimationFrame(() => {
          suppressCastTabClickRef.current = false;
        });
      }
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
    window.addEventListener('pointercancel', onUp);
  }, [syncCastTabsFade]);

  useEffect(() => {
    if (drawer !== 'none') {
      if (!drawerPrevFocusRef.current && document.activeElement instanceof HTMLElement) {
        drawerPrevFocusRef.current = document.activeElement;
      }
      window.requestAnimationFrame(() => {
        subsheetRef.current?.focus({ preventScroll: true });
      });
      return;
    }
    if (drawerPrevFocusRef.current) {
      const el = drawerPrevFocusRef.current;
      drawerPrevFocusRef.current = null;
      window.requestAnimationFrame(() => {
        if (el.isConnected) el.focus({ preventScroll: true });
      });
    }
  }, [drawer]);

  const chapterCues = currentChapter?.cues;
  const chapterName = (currentChapter?.title ?? book.currentChapterTitle)
    .replace(/^第\s*\d+\s*章(?:\s*·\s*)?/, '');
  const durationSec = Math.max(1, currentChapter?.durationSec ?? 360);
  const safeCurrentTimeSec = Math.max(0, Math.min(durationSec, currentTimeSec));
  const generatedRatio =
    currentChapter?.status === 'generating'
      ? (currentChapter.genPercent ?? 72) / 100
      : currentChapter?.status === 'ready'
        ? 1
        : 0.25;
  const maxSeekSec =
    currentChapter?.status === 'generating'
      ? Math.max(1, Math.floor(durationSec * generatedRatio))
      : durationSec;

  const activeSpeaker = book.cast.find((c) => c.id === activeCue?.characterId);
  const firstPendingCue = currentChapter?.status === 'generating'
    ? chapterCues?.find((cue) => cue.startSec > maxSeekSec)
    : undefined;

  const syncScriptScrollFade = useCallback(() => {
    const el = scriptStageRef.current;
    if (!el) return;
    setScriptFadeTop(el.scrollTop > 6);
    setScriptFadeBottom(el.scrollHeight - el.scrollTop - el.clientHeight > 6);
  }, []);

  useEffect(() => {
    syncScriptScrollFade();
    const el = scriptStageRef.current;
    if (!el || typeof ResizeObserver === 'undefined') return;
    const ro = new ResizeObserver(syncScriptScrollFade);
    ro.observe(el);
    if (el.firstElementChild) ro.observe(el.firstElementChild);
    return () => ro.disconnect();
  }, [book.id, currentChapter?.index, chapterCues, syncScriptScrollFade]);

  useEffect(() => {
    const cueEl = activeCueElRef.current;
    const stageEl = scriptStageRef.current;
    if (!stageEl || !cueEl) return;
    const targetTop =
      cueEl.offsetTop - stageEl.clientHeight * 0.34 + cueEl.clientHeight * 0.5;
    stageEl.scrollTo({ top: Math.max(0, targetTop) });
  }, [activeCue, book.id, currentChapter?.index]);

  const currentChapterPos = book.chapters.findIndex((c) => c.index === currentChapter?.index);
  const prevPlayableChapter =
    currentChapterPos > 0
      ? [...book.chapters.slice(0, currentChapterPos)]
          .reverse()
          .find((c) => c.status === 'ready' || c.status === 'generating')
      : undefined;
  const nextPlayableChapter =
    currentChapterPos >= 0
      ? book.chapters
          .slice(currentChapterPos + 1)
          .find((c) => c.status === 'ready' || c.status === 'generating')
      : undefined;
  const canPrev = Boolean(prevPlayableChapter);
  const canNext = Boolean(nextPlayableChapter);

  const openCastDrawer = (charId?: string) => {
    setSelectedCharId(charId ?? activeSpeaker?.id ?? book.cast[0]?.id ?? null);
    onChangeDrawer('cast');
  };

  const seekFromClientX = (clientX: number) => {
    if (!trackRef.current) return;
    const rect = trackRef.current.getBoundingClientRect();
    if (rect.width <= 0) return;
    const ratio = Math.max(0, Math.min(1, (clientX - rect.left) / rect.width));
    onSeek(Math.min(maxSeekSec, Math.round(ratio * durationSec)));
  };

  const handleTrackPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (e.pointerType === 'mouse' && e.button !== 0) return;
    draggingPointerIdRef.current = e.pointerId;
    e.currentTarget.setPointerCapture?.(e.pointerId);
    seekFromClientX(e.clientX);
  };

  const handleTrackPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (draggingPointerIdRef.current !== e.pointerId) return;
    seekFromClientX(e.clientX);
  };

  const handleTrackPointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    if (draggingPointerIdRef.current === e.pointerId) {
      draggingPointerIdRef.current = null;
    }
    if (e.currentTarget.hasPointerCapture?.(e.pointerId)) {
      e.currentTarget.releasePointerCapture?.(e.pointerId);
    }
  };

  const handleTrackKeyDown = (e: React.KeyboardEvent<HTMLDivElement>) => {
    let nextTime: number | null = null;
    if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') {
      nextTime = Math.max(0, Math.round(safeCurrentTimeSec - 5));
    } else if (e.key === 'ArrowRight' || e.key === 'ArrowUp') {
      nextTime = Math.min(maxSeekSec, Math.round(safeCurrentTimeSec + 5));
    } else if (e.key === 'PageDown') {
      nextTime = Math.max(0, Math.round(safeCurrentTimeSec - 15));
    } else if (e.key === 'PageUp') {
      nextTime = Math.min(maxSeekSec, Math.round(safeCurrentTimeSec + 15));
    } else if (e.key === 'Home') {
      nextTime = 0;
    } else if (e.key === 'End') {
      nextTime = maxSeekSec;
    }

    if (nextTime !== null) {
      e.preventDefault();
      onSeek(nextTime);
    }
  };

  const focusedChar =
    book.cast.find((c) => c.id === selectedCharId) ?? activeSpeaker ?? book.cast[0];
  const focusedCharId = focusedChar?.id;
  const isExpandableDrawer = (drawer === 'cast' && Boolean(focusedChar)) || drawer === 'queue';
  const sheetSnapMode: SheetSnapMode = !isExpandableDrawer
    ? 'closed'
    : drawerExpanded
      ? 'full'
      : 'half';

  const dismissDrawer = useCallback(() => {
    if (closingRef.current) return;
    stopAudition();
    closingRef.current = animateSheetDismiss(subsheetRef.current, scrimRef.current, () => {
      closingRef.current = null;
      onChangeDrawer('none');
    });
  }, [onChangeDrawer, stopAudition]);

  const handleSheetSnapChange = useCallback((next: SheetSnapMode) => {
    if (next === 'closed') {
      dismissDrawer();
      return;
    }
    setDrawerExpanded(next === 'full');
  }, [dismissDrawer]);

  const sheetHandle = useSheetDrag(
    sheetSnapMode,
    subsheetRef,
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
    if (drawer !== 'cast' || !focusedCharId) return;
    const rafId = window.requestAnimationFrame(() => {
      const btn = castTabBtnRefs.current[focusedCharId];
      btn?.scrollIntoView({ behavior: 'smooth', inline: 'center', block: 'nearest' });
      syncCastTabsFade();
    });
    return () => window.cancelAnimationFrame(rafId);
  }, [drawer, focusedCharId, syncCastTabsFade]);

  const playedPct = Math.min(100, Math.max(0, (safeCurrentTimeSec / durationSec) * 100));
  return (
    <div className="player-screen" role="region" aria-label="全屏播放器">
      {/* Symmetric Top Header */}
      <header className="player-topbar" inert={drawer !== 'none'}>
        <button
          type="button"
          className={`player-glass-icon-btn ${returnToReader ? '' : 'player-glass-icon-btn--collapse'} lg-surface lg-live lg-lens lg-lens--orb`}
          onClick={onClose}
          aria-label={returnToReader ? '返回阅读界面' : '收起播放器至听书浮条'}
        >
          {returnToReader ? <ChevronLeftIcon size={20} /> : <ChevronDownIcon size={20} />}
        </button>

        <div className="player-topbar__meta">
          <span className="player-topbar__kicker num-tabular">
            第 <strong className="player-topbar__cur">{currentChapter?.index ?? book.currentChapterIndex}</strong>
            <span className="player-topbar__sep" aria-hidden="true">/</span>
            {book.totalChapters} 章
          </span>
        </div>

        <button
          type="button"
          className="player-glass-icon-btn lg-surface lg-live lg-lens lg-lens--orb"
          onClick={() => onOpenAgentTune()}
          aria-label="唤起 AI 助手自然语言调音"
        >
          <AgentSparkIcon size={18} />
        </button>
      </header>

      {/* Editorial Stage: Compact Book Identity + Multi-Line Live Context Script */}
      <div className="player-center-stage" inert={drawer !== 'none'}>
        <div className="player-book-strip">
          <div className={`player-book-strip__cover ${isPlaying ? 'is-playing' : ''}`}>
            <BookCover book={book} size="sm" />
          </div>

          <div className="player-book-strip__info">
            <h1 className="player-title">{book.title}</h1>
            {chapterName && <p className="player-chap-name">{chapterName}</p>}

            <div className="player-book-strip__voice">
              {activeSpeaker ? (
                <button
                  type="button"
                  className="speaker-capsule lg-surface lg-live lg-lens lg-lens--dock"
                  onClick={() => openCastDrawer(activeSpeaker.id)}
                  aria-label={`当前发声角色 ${activeSpeaker.name}，音色 ${activeSpeaker.voiceName}${activeSpeaker.locked ? '（声线已锁定）' : ''}，点击调整声音`}
                >
                  <WaveBars active={isPlaying} compact />
                  <span className="speaker-capsule__name">{activeSpeaker.name}</span>
                  <span className="speaker-capsule__sep" aria-hidden="true">·</span>
                  <span className="speaker-capsule__voice">{activeSpeaker.voiceName}</span>
                  {activeSpeaker.locked && (
                    <span className="speaker-capsule__lock lg-state" aria-hidden="true">
                      <LockIcon size={11} />
                    </span>
                  )}
                  <ChevronRightIcon size={12} className="speaker-capsule__chevron" />
                </button>
              ) : book.hasMultiVoice ? (
                <button
                  type="button"
                  className="speaker-capsule lg-surface lg-live lg-lens lg-lens--dock"
                  onClick={() => openCastDrawer()}
                >
                  <CastUsersIcon size={13} />
                  <span className="speaker-capsule__name">角色与声线</span>
                  <ChevronRightIcon size={12} className="speaker-capsule__chevron" />
                </button>
              ) : (
                <button
                  type="button"
                  className="speaker-capsule speaker-capsule--unvoiced lg-surface lg-live lg-lens lg-lens--dock"
                  onClick={() => onOpenAgentTune(`把《${book.title}》做成多人有声书`)}
                >
                  <AgentSparkIcon size={12} className="speaker-capsule__spark" />
                  <span className="speaker-capsule__cta">生成配音</span>
                  <ChevronRightIcon size={12} className="speaker-capsule__chevron" />
                </button>
              )}
            </div>
          </div>
        </div>

        <div
          ref={scriptStageRef}
          onScroll={syncScriptScrollFade}
          className={[
            'player-script-stage',
            scriptFadeTop ? 'has-fade-top' : '',
            scriptFadeBottom ? 'has-fade-bottom' : '',
          ]
            .filter(Boolean)
            .join(' ')}
          role="region"
          aria-label="当前章节多角色台词与上下文"
        >
          {chapterCues?.length ? (
            <div className="player-script-list">
              {chapterCues.map((cue, idx) => {
                const speaker = book.cast.find((c) => c.id === cue.characterId) ?? book.cast[0];
                const isNarrator = !speaker || speaker.roleType === 'narrator';
                const isActive = cue === activeCue;
                const isPast = !isActive && cue.endSec <= safeCurrentTimeSec;
                const isPending = currentChapter?.status === 'generating' && cue.startSec > maxSeekSec;
                const showPendingLabel = cue === firstPendingCue;
                const prevSpeakerId = chapterCues[idx - 1]?.characterId;
                const showSpeakerHead = isActive || !isNarrator || prevSpeakerId !== cue.characterId;

                return (
                  <div
                    key={`${cue.startSec}-${idx}`}
                    ref={isActive ? activeCueElRef : undefined}
                    className={[
                      'script-cue',
                      isActive ? 'is-active' : '',
                      isPast ? 'is-past' : '',
                      isNarrator ? 'is-narrator' : 'is-dialogue',
                    ]
                      .filter(Boolean)
                      .join(' ')}
                  >
                    {((showSpeakerHead && speaker) || showPendingLabel) && (
                      <div className="script-cue__head">
                        {showSpeakerHead && speaker && (
                          <button
                            type="button"
                            className="script-cue__speaker"
                            onClick={() => openCastDrawer(speaker.id)}
                            aria-label={`调整 ${speaker.name} 的配音`}
                          >
                            {!isNarrator && <span className="script-cue__role-dot" aria-hidden="true" />}
                            <span className="script-cue__speaker-name">{speaker.name}</span>
                          </button>
                        )}
                        {showPendingLabel && (
                          <span className="script-cue__time num-tabular">音频待生成</span>
                        )}
                      </div>
                    )}

                    <button
                      type="button"
                      className="script-cue__body"
                      aria-current={isActive ? 'step' : undefined}
                      disabled={isPending}
                      onClick={() => onSeek(cue.startSec)}
                    >
                      {cue.text}
                    </button>
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="player-script-list player-script-list--unvoiced">
              <p className="script-unvoiced-para">本章暂无同步台词</p>
            </div>
          )}
        </div>
      </div>

      {/* Concentric 22px Glass Control Console (12px pad -> 11px inner utility buttons) */}
      <div className="player-console surface-card" inert={drawer !== 'none'}>
        <div className="optical-scrubber">
          <div
            ref={trackRef}
            className="optical-scrubber__hit"
            onPointerDown={handleTrackPointerDown}
            onPointerMove={handleTrackPointerMove}
            onPointerUp={handleTrackPointerUp}
            onPointerCancel={handleTrackPointerUp}
            onLostPointerCapture={handleTrackPointerUp}
            onKeyDown={handleTrackKeyDown}
            role="slider"
            aria-label="播放进度"
            aria-valuemin={0}
            aria-valuemax={durationSec}
            aria-valuenow={Math.floor(safeCurrentTimeSec)}
            aria-valuetext={`${formatTime(safeCurrentTimeSec)} / ${formatTime(durationSec)}`}
            tabIndex={0}
          >
            <div className="optical-scrubber__rail lg-well">
              {generatedRatio < 1 && (
                <div
                  className="optical-scrubber__cached"
                  style={{ width: `${Math.round(generatedRatio * 100)}%` }}
                />
              )}
              <div
                className="optical-scrubber__fill"
                style={{
                  width:
                    playedPct <= 0.1
                      ? '0%'
                      : `clamp(8px, calc(${playedPct}% + 2px), 100%)`,
                }}
              />
            </div>
            <span
              className="optical-scrubber__knob lg-droplet"
              style={{ left: `clamp(7px, ${playedPct}%, calc(100% - 7px))` }}
            />
          </div>

          <div className="optical-scrubber__times num-tabular">
            <span className="optical-scrubber__time">{formatTime(safeCurrentTimeSec)}</span>
            {currentChapter?.status === 'generating' && (
              <span className="optical-scrubber__status">合成中 {currentChapter.genPercent ?? 72}%</span>
            )}
            <span className="optical-scrubber__time optical-scrubber__time--end">
              {formatTime(durationSec)}
            </span>
          </div>
        </div>

        <div className="transport-bar">
          <button
            type="button"
            className="transport-icon-btn"
            disabled={!canPrev}
            onClick={() => prevPlayableChapter && onChangeChapter(prevPlayableChapter.index)}
            aria-label="上一章"
          >
            <SkipPrevIcon size={20} />
          </button>

          <button
            type="button"
            className="transport-icon-btn"
            onClick={() => onSkip(-15)}
            aria-label="后退 15 秒"
          >
            <Rewind15Icon size={24} />
          </button>

          <button
            type="button"
            className="transport-main-play lg-action"
            onClick={onTogglePlay}
            aria-label={isPlaying ? '暂停' : '播放'}
          >
            {isPlaying ? <PauseIcon size={22} /> : <PlayIcon size={22} />}
          </button>

          <button
            type="button"
            className="transport-icon-btn"
            onClick={() => onSkip(15)}
            aria-label="前进 15 秒"
          >
            <Forward15Icon size={24} />
          </button>

          <button
            type="button"
            className="transport-icon-btn"
            disabled={!canNext}
            onClick={() => nextPlayableChapter && onChangeChapter(nextPlayableChapter.index)}
            aria-label="下一章"
          >
            <SkipNextIcon size={20} />
          </button>
        </div>

        <div className="console-actions">
          <button
            type="button"
            className={`console-action-pill ${drawer === 'speed' ? 'is-active lg-state' : speed !== 1 ? 'is-configured lg-state' : ''}`}
            onClick={() => onChangeDrawer(drawer === 'speed' ? 'none' : 'speed')}
            aria-expanded={drawer === 'speed'}
            aria-haspopup="dialog"
            aria-label={`播放语速：${speed.toFixed(1)}x`}
          >
            <span className="console-action-pill__num num-tabular">{speed.toFixed(1)}x</span>
          </button>

          <button
            type="button"
            className={`console-action-pill ${drawer === 'timer' ? 'is-active lg-state' : sleepTimer !== '关闭' ? 'is-configured lg-state' : ''}`}
            onClick={() => onChangeDrawer(drawer === 'timer' ? 'none' : 'timer')}
            aria-expanded={drawer === 'timer'}
            aria-haspopup="dialog"
            aria-label={`睡眠定时：${sleepTimer}`}
          >
            <TimerIcon size={15} />
            <span className="console-action-pill__label num-tabular">
              {TIMER_PILL_LABELS[sleepTimer] ?? sleepTimer}
            </span>
          </button>

          <button
            type="button"
            className={`console-action-pill ${drawer === 'cast' ? 'is-active lg-state' : ''}`}
            onClick={() => openCastDrawer()}
            aria-expanded={drawer === 'cast'}
            aria-haspopup="dialog"
          >
            <CastUsersIcon size={15} />
            <span className="console-action-pill__label">
              {book.cast.length > 0 ? '角色' : '配音'}
            </span>
          </button>

          <button
            type="button"
            className={`console-action-pill ${drawer === 'queue' ? 'is-active lg-state' : ''}`}
            onClick={() => onChangeDrawer(drawer === 'queue' ? 'none' : 'queue')}
            aria-expanded={drawer === 'queue'}
            aria-haspopup="dialog"
          >
            <QueueIcon size={15} />
            <span className="console-action-pill__label">目录</span>
          </button>
        </div>
      </div>

      {/* Concentric Sub-Sheets */}
      {drawer !== 'none' && (
        <div ref={scrimRef} className="sheet-scrim" onClick={dismissDrawer}>
          <div
            ref={subsheetRef}
            tabIndex={-1}
            className={[
              'player-subsheet lg-surface-sheet',
              isExpandableDrawer ? 'player-subsheet--expandable' : '',
              isExpandableDrawer ? (drawerExpanded ? 'is-full' : 'is-half') : '',
              drawer === 'cast' && focusedChar ? 'player-subsheet--cast' : '',
              drawer === 'queue' ? 'player-subsheet--queue' : '',
            ]
              .filter(Boolean)
              .join(' ')}
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-labelledby="player-subsheet-title"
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

            {drawer === 'speed' && (
              <>
                <header className="subsheet-header row-between">
                  <h3 id="player-subsheet-title" className="subsheet-title">播放语速</h3>
                  <button
                    type="button"
                    className="ghost-icon-btn"
                    aria-label="关闭"
                    onClick={dismissDrawer}
                  >
                    <CloseIcon size={16} />
                  </button>
                </header>
                <div className="subsheet-body">
                  <div className="choice-grid choice-grid--speed">
                    {SPEEDS.map((sp) => (
                      <button
                        key={sp}
                        type="button"
                        className={`choice-pill lg-plaque agent-glass ${speed === sp ? 'is-selected lg-state' : ''}`}
                        aria-pressed={speed === sp}
                        aria-label={`${sp.toFixed(1)}x`}
                        onClick={() => {
                          onChangeSpeed(sp);
                          onChangeDrawer('none');
                        }}
                      >
                        {sp.toFixed(1)}x
                      </button>
                    ))}
                  </div>
                </div>
              </>
            )}

            {drawer === 'timer' && (
              <>
                <header className="subsheet-header row-between">
                  <h3 id="player-subsheet-title" className="subsheet-title">睡眠定时</h3>
                  <button
                    type="button"
                    className="ghost-icon-btn"
                    aria-label="关闭"
                    onClick={dismissDrawer}
                  >
                    <CloseIcon size={16} />
                  </button>
                </header>
                <div className="subsheet-body">
                  <div className="choice-grid">
                    {TIMERS.map((t) => (
                      <button
                        key={t}
                        type="button"
                        className={`choice-pill lg-plaque agent-glass ${sleepTimer === t ? 'is-selected lg-state' : ''}`}
                        aria-pressed={sleepTimer === t}
                        onClick={() => {
                          onChangeSleepTimer(t);
                          onChangeDrawer('none');
                        }}
                      >
                        {t}
                      </button>
                    ))}
                  </div>
                </div>
              </>
            )}

            {drawer === 'cast' && (
              <>
                <header className="subsheet-header row-between">
                  <h3 id="player-subsheet-title" className="subsheet-title">角色与声线</h3>
                  <button
                    type="button"
                    className="ghost-icon-btn"
                    aria-label="关闭"
                    onClick={dismissDrawer}
                  >
                    <CloseIcon size={16} />
                  </button>
                </header>

                {book.cast.length > 0 && (
                  <div
                    ref={castTabsRef}
                    onScroll={syncCastTabsFade}
                    onPointerDown={handleCastTabsPointerDown}
                    className={[
                      'cast-tabs-row',
                      castTabsFadeLeft ? 'has-fade-left' : '',
                      castTabsFadeRight ? 'has-fade-right' : '',
                      isDraggingCastTabs ? 'is-dragging' : '',
                    ]
                      .filter(Boolean)
                      .join(' ')}
                  >
                    {book.cast.map((ch) => {
                      const isFocused = focusedChar?.id === ch.id;
                      return (
                        <button
                          key={ch.id}
                          ref={(el) => {
                            castTabBtnRefs.current[ch.id] = el;
                          }}
                          type="button"
                          className={`cast-tab-pill lg-plaque agent-glass ${isFocused ? 'is-selected lg-state' : ''}`}
                          aria-pressed={isFocused}
                          aria-label={ch.locked ? `${ch.name}，声线已锁定` : ch.name}
                          onClick={() => {
                            if (suppressCastTabClickRef.current) return;
                            setSelectedCharId(ch.id);
                          }}
                        >
                          <span>{ch.name}</span>
                          {ch.locked && (
                            <span className="cast-tab-pill__lock" aria-hidden="true">
                              <LockIcon size={12} />
                            </span>
                          )}
                        </button>
                      );
                    })}
                  </div>
                )}

                {focusedChar ? (
                  <>
                    <div className="cast-focus-head row-between">
                      <div className="cast-focal-head">
                        <strong className="cast-focal-head__name">{focusedChar.name}</strong>
                        {focusedChar.aliases && (
                          <>
                            <span className="cast-focal-head__sep" aria-hidden="true">·</span>
                            <span className="cast-focal-head__aliases">{focusedChar.aliases}</span>
                          </>
                        )}
                      </div>
                      <button
                        type="button"
                        className={`lock-toggle-pill lg-well ${focusedChar.locked ? 'is-locked lg-state' : ''}`}
                        aria-pressed={focusedChar.locked}
                        onClick={() => onToggleLockCast(book.id, focusedChar.id)}
                      >
                        {focusedChar.locked ? <LockIcon size={12} /> : <UnlockIcon size={12} />}
                        <span>{focusedChar.locked ? '已锁定' : '锁定'}</span>
                      </button>
                    </div>

                    <div className="subsheet-body subsheet-body--cast">
                      <div className="hairline-list cast-voices-list">
                        {focusedChar.alternatives.map((alt) => {
                          const isCurrent = focusedChar.voiceId === alt.id;
                          const isAud = auditioningId === alt.id;
                          return (
                            <div key={alt.id} className="hairline-row">
                              <div className="hairline-row__main">
                                <strong>{alt.name}</strong>
                                <span className="hairline-row__desc">{alt.styleSummary}</span>
                              </div>
                              <div className="hairline-row__controls">
                                <button
                                  type="button"
                                  className={`circle-utility-btn lg-well ${isAud ? 'is-active lg-state' : ''}`}
                                  aria-pressed={isAud}
                                  onClick={() => triggerAudition(alt.id, alt.toneHz, alt.cadence)}
                                  aria-label={`试听 ${alt.name}`}
                                >
                                  {isAud ? <WaveBars active compact /> : <VolumeIcon size={14} />}
                                </button>
                                <button
                                  type="button"
                                  className={`pill-select-btn lg-well ${isCurrent ? 'is-selected lg-state' : ''}`}
                                  aria-pressed={isCurrent}
                                  onClick={() => {
                                    if (!isCurrent) {
                                      onSwapCharacterVoice(book.id, focusedChar.id, alt.id);
                                    }
                                  }}
                                >
                                  {isCurrent ? '当前' : '选用'}
                                </button>
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    </div>

                    <div className="cast-subsheet-footer">
                      <button
                        type="button"
                        className="btn-well lg-well btn-full"
                        onClick={() => {
                          onChangeDrawer('none');
                          onOpenAgentTune(`把${focusedChar.name}的声音调得再低沉克制一点`);
                        }}
                      >
                        <AgentSparkIcon size={14} />
                        <span>AI 调音</span>
                      </button>
                    </div>
                  </>
                ) : (
                  <div className="subsheet-body">
                    <div className="focal-plaque lg-plaque agent-glass">
                      <h4 className="focal-card__title">《{book.title}》尚未配音</h4>
                      <button
                        type="button"
                        className="btn-primary btn-full"
                        onClick={() => {
                          onChangeDrawer('none');
                          onOpenAgentTune(`把《${book.title}》做成多人有声书`);
                        }}
                      >
                        <AgentSparkIcon size={14} />
                        <span>创建配音方案</span>
                      </button>
                    </div>
                  </div>
                )}
              </>
            )}

            {drawer === 'queue' && (
              <>
                <header className="subsheet-header row-between">
                  <h3 id="player-subsheet-title" className="subsheet-title">目录</h3>
                  <button
                    type="button"
                    className="ghost-icon-btn"
                    aria-label="关闭"
                    onClick={dismissDrawer}
                  >
                    <CloseIcon size={16} />
                  </button>
                </header>
                <div className="subsheet-body">
                  <div className="hairline-list">
                  {book.chapters.map((ch) => {
                    const isCur = ch.index === currentChapter?.index;
                    const pct = Math.max(0, Math.min(100, ch.genPercent ?? 0));
                    return (
                      <div
                        key={ch.index}
                        className={[
                          'hairline-row',
                          isCur ? 'is-current' : '',
                          `is-${ch.status}`,
                        ]
                          .filter(Boolean)
                          .join(' ')}
                      >
                        <button
                          type="button"
                          className="queue-item-btn num-tabular"
                          disabled={ch.status === 'queued' || ch.status === 'failed'}
                          aria-current={isCur ? 'true' : undefined}
                          onClick={() => {
                            onChangeChapter(ch.index, true);
                            onChangeDrawer('none');
                          }}
                        >
                          <div className="hairline-row__title">
                            {isCur && <WaveBars active={isPlaying} compact />}
                            <strong>{ch.title}</strong>
                          </div>
                          <span className="hairline-row__desc">
                            {formatTime(ch.durationSec)}
                            {ch.status === 'failed' && (
                              <>
                                <span className="queue-item__sep" aria-hidden="true">·</span>
                                <span className="queue-item-status--error">合成中断</span>
                              </>
                            )}
                          </span>
                        </button>

                        {ch.status === 'ready' && isCur && (
                          <span className="queue-status-pill queue-status-pill--accent">
                            {isPlaying ? '播放中' : '当前'}
                          </span>
                        )}
                        {ch.status === 'generating' && (
                          <span className="queue-status-pill queue-status-pill--accent">
                            合成 {pct}%
                          </span>
                        )}
                        {ch.status === 'queued' && (
                          <span className="queue-status-pill lg-well">
                            {ch.generationScheduled ? '排队中' : '未生成'}
                          </span>
                        )}
                        {ch.status === 'failed' && (
                          <button
                            type="button"
                            className="queue-status-pill queue-status-pill--retry"
                            aria-label={`重试 ${ch.title}`}
                            onClick={() => onRetryChapter(book.id, ch.index)}
                          >
                            <RefreshIcon size={11} />
                            <span>重试</span>
                          </button>
                        )}
                        {ch.status === 'generating' && (
                          <div className="well-progress lg-well queue-gen-progress" aria-hidden="true">
                            <div className="well-progress__fill" style={{ width: `${pct}%` }} />
                          </div>
                        )}
                      </div>
                    );
                  })}
                  </div>
                </div>
              </>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
