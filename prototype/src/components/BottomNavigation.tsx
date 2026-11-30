import React, { useCallback, useEffect, useRef, useState } from 'react';
import type { BookItem, PrimaryTab } from '../data/mockData';
import {
  AgentSparkIcon,
  BookCover,
  BookshelfIcon,
  ChevronDownIcon,
  ChevronUpIcon,
  DiscoverIcon,
  HeadphonesIcon,
  PauseIcon,
  PlayIcon,
  SearchIcon,
  VolumeIcon,
  WaveBars,
} from './Icons';

export type RadialActionId = 'mini' | 'player' | 'voice';

interface BottomNavigationProps {
  activeTab: PrimaryTab;
  onSelectTab: (tab: PrimaryTab) => void;
  onOpenAgent: () => void;
  onOpenVoiceAgent: () => void;
  hasAudioSession?: boolean;
  activeBook: BookItem;
  currentSpeakerName?: string;
  isPlaying: boolean;
  progressRatio: number;
  miniCollapsed: boolean;
  orbMenuOpen: boolean;
  onSetOrbMenuOpen: (open: boolean) => void;
  onTogglePlay: () => void;
  onToggleMiniCollapsed: () => void;
  onOpenPlayer: () => void;
}

const TABS: { id: PrimaryTab; label: string }[] = [
  { id: 'bookshelf', label: '书架' },
  { id: 'discover', label: '发现' },
  { id: 'listen', label: '听书' },
];

interface RadialBubbleSpec {
  id: RadialActionId;
  dx: number;
  dy: number;
}

/* Exact R=118px concentric 26°-step arc (38°, 64°, 90°): top bubble coaxial (dx=0) with Orb & safe inside --page-px */
const RADIAL_BUBBLES: RadialBubbleSpec[] = [
  { id: 'mini', dx: -93, dy: -73 },
  { id: 'player', dx: -52, dy: -106 },
  { id: 'voice', dx: 0, dy: -118 },
];

export const BottomNavigation: React.FC<BottomNavigationProps> = ({
  activeTab,
  onSelectTab,
  onOpenAgent,
  onOpenVoiceAgent,
  hasAudioSession = true,
  activeBook,
  currentSpeakerName,
  isPlaying,
  progressRatio,
  miniCollapsed,
  orbMenuOpen,
  onSetOrbMenuOpen,
  onTogglePlay,
  onToggleMiniCollapsed,
  onOpenPlayer,
}) => {
  const activeIndex = TABS.findIndex((t) => t.id === activeTab);
  const orbRef = useRef<HTMLButtonElement | null>(null);
  const holdTimerRef = useRef<number | null>(null);
  const activePointerIdRef = useRef<number | null>(null);
  const pointerOriginRef = useRef<{ x: number; y: number } | null>(null);
  const orbCenterRef = useRef<{ x: number; y: number } | null>(null);
  const isDragModeRef = useRef<boolean>(false);
  const suppressNextClickRef = useRef<boolean>(false);
  const hoveredBubbleRef = useRef<RadialActionId | null>(null);

  const [isPressingOrb, setIsPressingOrb] = useState(false);
  const [hoveredBubble, setHoveredBubble] = useState<RadialActionId | null>(null);

  const setHoverSafe = useCallback((id: RadialActionId | null) => {
    hoveredBubbleRef.current = id;
    setHoveredBubble(id);
  }, []);

  const clearHoldTimer = useCallback(() => {
    if (holdTimerRef.current !== null) {
      window.clearTimeout(holdTimerRef.current);
      holdTimerRef.current = null;
    }
  }, []);

  useEffect(() => () => clearHoldTimer(), [clearHoldTimer]);

  useEffect(() => {
    if (!orbMenuOpen) {
      setHoverSafe(null);
      isDragModeRef.current = false;
    }
  }, [orbMenuOpen, setHoverSafe]);

  const executeBubbleAction = useCallback(
    (id: RadialActionId) => {
      onSetOrbMenuOpen(false);
      setHoverSafe(null);
      if (id === 'mini') {
        onToggleMiniCollapsed();
      } else if (id === 'player') {
        onOpenPlayer();
      } else if (id === 'voice') {
        onOpenVoiceAgent();
      }
    },
    [onOpenPlayer, onOpenVoiceAgent, onSetOrbMenuOpen, onToggleMiniCollapsed, setHoverSafe]
  );

  const hitTestBubble = useCallback((clientX: number, clientY: number): RadialActionId | null => {
    const center = orbCenterRef.current;
    if (!center) return null;
    const distFromOrb = Math.hypot(clientX - center.x, clientY - center.y);
    if (distFromOrb < 32) return null;

    let bestId: RadialActionId | null = null;
    let bestDist = Infinity;

    for (const b of RADIAL_BUBBLES) {
      const d = Math.hypot(clientX - (center.x + b.dx), clientY - (center.y + b.dy));
      if (d < bestDist) {
        bestDist = d;
        bestId = b.id;
      }
    }

    return bestDist <= 56 ? bestId : null;
  }, []);

  const handleSelectTab = (tab: PrimaryTab) => {
    if (orbMenuOpen) onSetOrbMenuOpen(false);
    onSelectTab(tab);
  };

  const renderTabIcon = (id: PrimaryTab, active: boolean) => {
    if (id === 'bookshelf') return <BookshelfIcon size={20} filled={active} />;
    if (id === 'discover') return <DiscoverIcon size={20} filled={active} />;
    return <HeadphonesIcon size={20} filled={active} />;
  };

  const handleOrbPointerDown = (e: React.PointerEvent<HTMLButtonElement>) => {
    if (!e.isPrimary || e.button !== 0) return;

    clearHoldTimer();
    activePointerIdRef.current = e.pointerId;
    pointerOriginRef.current = { x: e.clientX, y: e.clientY };
    suppressNextClickRef.current = false;
    isDragModeRef.current = false;
    setIsPressingOrb(true);

    const rect = e.currentTarget.getBoundingClientRect();
    orbCenterRef.current = {
      x: rect.left + rect.width / 2,
      y: rect.top + rect.height / 2,
    };

    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch {
      // Ignore
    }

    if (orbMenuOpen) return;

    holdTimerRef.current = window.setTimeout(() => {
      holdTimerRef.current = null;
      isDragModeRef.current = true;
      suppressNextClickRef.current = true;
      onSetOrbMenuOpen(true);
    }, 200);
  };

  const handleOrbPointerMove = (e: React.PointerEvent<HTMLButtonElement>) => {
    if (activePointerIdRef.current !== e.pointerId) return;

    if (isDragModeRef.current) {
      setHoverSafe(hitTestBubble(e.clientX, e.clientY));
      return;
    }

    const origin = pointerOriginRef.current;
    if (origin) {
      const dx = e.clientX - origin.x;
      const dy = e.clientY - origin.y;
      const dist = Math.hypot(dx, dy);
      if (dist > 14 && (dx < -6 || dy < -6)) {
        clearHoldTimer();
        isDragModeRef.current = true;
        suppressNextClickRef.current = true;
        onSetOrbMenuOpen(true);
        setHoverSafe(hitTestBubble(e.clientX, e.clientY));
      } else if (dist > 14) {
        clearHoldTimer();
      }
    }
  };

  const finishOrbGesture = (e: React.PointerEvent<HTMLButtonElement>, cancelled = false) => {
    if (activePointerIdRef.current !== e.pointerId) return;
    clearHoldTimer();
    setIsPressingOrb(false);
    activePointerIdRef.current = null;
    pointerOriginRef.current = null;

    if (e.currentTarget.hasPointerCapture?.(e.pointerId)) {
      try {
        e.currentTarget.releasePointerCapture(e.pointerId);
      } catch {
        // Ignore
      }
    }

    if (isDragModeRef.current) {
      const target = cancelled ? null : hoveredBubbleRef.current;
      isDragModeRef.current = false;
      if (target) {
        executeBubbleAction(target);
      } else {
        onSetOrbMenuOpen(false);
        setHoverSafe(null);
      }
    }
  };

  const handleOrbClick = () => {
    if (suppressNextClickRef.current) {
      suppressNextClickRef.current = false;
      return;
    }
    if (orbMenuOpen) {
      onSetOrbMenuOpen(false);
      return;
    }
    onOpenAgent();
  };

  const handleOrbContextMenu = (e: React.MouseEvent) => {
    e.preventDefault();
    clearHoldTimer();
    isDragModeRef.current = false;
    setIsPressingOrb(false);
    onSetOrbMenuOpen(!orbMenuOpen);
  };

  const getBubbleMeta = (id: RadialActionId) => {
    if (id === 'mini') {
      return {
        label: miniCollapsed ? '恢复听书浮条' : '收起听书浮条',
        icon: miniCollapsed ? (
          <ChevronUpIcon size={20} className="orb-bubble__chevron-up" />
        ) : (
          <ChevronDownIcon size={20} className="orb-bubble__chevron-down" />
        ),
        accent: miniCollapsed,
      };
    }
    if (id === 'player') {
      return {
        label: '打开全屏播放器',
        icon: <HeadphonesIcon size={18} />,
        accent: false,
      };
    }
    return {
      label: hasAudioSession ? '调整声线' : '找书',
      icon: hasAudioSession ? <VolumeIcon size={18} /> : <SearchIcon size={18} />,
      accent: false,
    };
  };

  const orbSize = 60;
  const orbCenter = orbSize / 2;
  const ringRadius = 25;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const clampedProgress = Math.min(1, Math.max(0.05, progressRatio));
  const strokeDashoffset = ringCircumference - clampedProgress * ringCircumference;

  const hideMiniBar = !hasAudioSession || miniCollapsed;
  const showTuckedRing = hasAudioSession && miniCollapsed;

  const orbStateSuffix = showTuckedRing
    ? `（听书已收起，${isPlaying ? '正在播放' : '已暂停'}）`
    : '';
  const orbAriaLabel = `多功能晶球：单击打开 AI 助手，长按并滑动至悬浮气泡触发快捷操作${orbStateSuffix}`;

  const orbInnerContent = (
    <>
      {showTuckedRing && (
        <svg className="multifunc-orb__ring crisp-svg" viewBox={`0 0 ${orbSize} ${orbSize}`} aria-hidden="true">
          <circle
            className="multifunc-orb__ring-track"
            cx={orbCenter}
            cy={orbCenter}
            r={ringRadius}
            fill="none"
            strokeWidth="1.6"
          />
          <circle
            className="multifunc-orb__ring-progress"
            cx={orbCenter}
            cy={orbCenter}
            r={ringRadius}
            fill="none"
            strokeWidth="1.6"
            strokeLinecap="round"
            strokeDasharray={ringCircumference}
            strokeDashoffset={strokeDashoffset}
            transform={`rotate(-90 ${orbCenter} ${orbCenter})`}
          />
        </svg>
      )}

      <span className="multifunc-orb__glyph" aria-hidden="true">
        <AgentSparkIcon size={showTuckedRing ? 18 : 20} />
        {showTuckedRing && (
          <span className="multifunc-orb__wave">
            <WaveBars active={isPlaying} compact />
          </span>
        )}
      </span>

    </>
  );

  return (
    <div
      className={`nav-shell${orbMenuOpen ? ' is-radial-open' : ''}`}
    >
      {/* Pre-composited light touch-outside layer */}
      <div
        className={`orb-radial-scrim ${orbMenuOpen ? 'is-open' : ''}`}
        onClick={() => onSetOrbMenuOpen(false)}
        aria-hidden="true"
      />

      {/* Pure Icon-Only Crystal Glass Radial Bubbles (ZERO ugly text boxes!) */}
      <div
        id="orb-radial-fan"
        className={`orb-radial-anchor ${orbMenuOpen ? 'is-open' : ''}`}
        role="group"
        aria-label="多功能球滑动气泡"
        aria-hidden={!orbMenuOpen}
        inert={!orbMenuOpen}
      >
        {RADIAL_BUBBLES.map((b, idx) => {
          const meta = getBubbleMeta(b.id);
          const isHot = hoveredBubble === b.id;
          return (
            <button
              key={b.id}
              type="button"
              tabIndex={orbMenuOpen ? 0 : -1}
              className={`orb-bubble lg-surface lg-live lg-lens lg-lens--orb ${isHot ? 'is-hot lg-state' : ''} ${meta.accent ? 'is-accent' : ''}`}
              style={{
                '--bx': `${b.dx}px`,
                '--by': `${b.dy}px`,
                '--b-delay': `${idx * 20}ms`,
              }}
              aria-label={meta.label}
              onMouseEnter={() => orbMenuOpen && setHoverSafe(b.id)}
              onMouseLeave={() => orbMenuOpen && !isDragModeRef.current && setHoverSafe(null)}
              onClick={(e) => {
                e.stopPropagation();
                executeBubbleAction(b.id);
              }}
            >
              <span className="orb-bubble__icon" aria-hidden="true">
                {meta.icon}
              </span>
            </button>
          );
        })}
      </div>

      {/* Concentric Full-Capsule Mini-Player (9999px outer + 50% circular cover disc & buttons!) */}
      <div
        className={`mini-player lg-surface lg-live lg-lens lg-lens--dock ${hideMiniBar ? 'is-tucked' : ''}`}
        role="region"
        aria-label="听书浮条"
        aria-hidden={hideMiniBar}
        inert={hideMiniBar}
      >
        <button
          type="button"
          className="mini-player__main"
          onClick={onOpenPlayer}
          aria-label={`展开《${activeBook.title}》全屏播放器`}
          tabIndex={miniCollapsed ? -1 : undefined}
        >
          <BookCover book={activeBook} size="disc" />
          <div className="mini-player__meta">
            <div className="mini-player__title-row">
              <span className="mini-player__title">{activeBook.title}</span>
              {currentSpeakerName && (
                <span className="mini-player__speaker">
                  <WaveBars active={isPlaying} compact />
                  <span>{currentSpeakerName}</span>
                </span>
              )}
            </div>
            <div className="mini-player__chap">{activeBook.currentChapterTitle}</div>
          </div>
        </button>

        <div className="mini-player__actions">
          <button
            type="button"
            className="mini-player__play-btn lg-action"
            onClick={onTogglePlay}
            aria-label={isPlaying ? '暂停播放' : '继续播放'}
            tabIndex={miniCollapsed ? -1 : undefined}
          >
            {isPlaying ? <PauseIcon size={14} /> : <PlayIcon size={14} />}
          </button>
          <button
            type="button"
            className="mini-player__fold-btn"
            onClick={onToggleMiniCollapsed}
            aria-label="收起听书浮条至右下角晶球"
            tabIndex={miniCollapsed ? -1 : undefined}
          >
            <ChevronDownIcon size={16} />
          </button>
        </div>

        <div className="mini-player__progress" aria-hidden="true">
          <span style={{ width: `${(clampedProgress * 100).toFixed(1)}%` }} />
        </div>
      </div>

      {/* Floating Dual-Island Liquid Glass Dock */}
      <div className="dual-dock">
        <div
          className="dual-dock__tabs lg-surface lg-live lg-lens"
          role="navigation"
          aria-label="主导航"
        >
          <div
            className="dual-dock__indicator lg-droplet"
            style={{ transform: `translateX(${Math.max(0, activeIndex) * 100}%)` }}
            aria-hidden="true"
          />
          {TABS.map((tab) => {
            const active = tab.id === activeTab;
            return (
              <button
                key={tab.id}
                type="button"
                className={`dual-dock__tab ${active ? 'is-active' : ''}`}
                onClick={() => handleSelectTab(tab.id)}
                aria-current={active ? 'page' : undefined}
              >
                <span className="dual-dock__icon-wrap" aria-hidden="true">
                  {renderTabIcon(tab.id, active)}
                </span>
                <span className="dual-dock__label">{tab.label}</span>
              </button>
            );
          })}
        </div>

        <button
          ref={orbRef}
          type="button"
          className={`multifunc-orb lg-surface lg-live lg-lens ${showTuckedRing ? 'has-tucked-audio' : ''} ${orbMenuOpen ? 'is-radial-open' : ''} ${isPressingOrb ? 'is-pressing' : ''}`}
          onPointerDown={handleOrbPointerDown}
          onPointerMove={handleOrbPointerMove}
          onPointerUp={(e) => finishOrbGesture(e, false)}
          onPointerCancel={(e) => finishOrbGesture(e, true)}
          onLostPointerCapture={(e) => finishOrbGesture(e, true)}
          onClick={handleOrbClick}
          onContextMenu={handleOrbContextMenu}
          aria-expanded={orbMenuOpen}
          aria-controls="orb-radial-fan"
          aria-label={orbAriaLabel}
        >
          {orbInnerContent}
        </button>
      </div>
    </div>
  );
};
