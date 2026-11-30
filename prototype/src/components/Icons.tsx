import React from 'react';
import {
  ArrowUp,
  ArrowUpDown,
  BookOpen,
  Bookmark,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Compass,
  Copy,
  Download,
  Ellipsis,
  Highlighter,
  List,
  Maximize2,
  Minimize2,
  Minus,
  Moon,
  Plus,
  RefreshCw,
  RotateCcw,
  RotateCw,
  Search,
  Sun,
  Timer,
  Trash2,
  Type,
  Users,
  Volume2,
  X,
} from 'lucide-react';
import type { BookItem } from '../data/mockData';

interface IconProps {
  size?: number;
  filled?: boolean;
  className?: string;
}

/* Snap icon dimensions to clean integers to prevent subpixel stroke blur */
const snap = (s: number) => Math.round(s);
const svgClass = (cls?: string) => (cls ? `crisp-svg ${cls}` : 'crisp-svg');

/* True screen-pixel optical stroke: maps 11..24px icons onto 1.24..1.62px rendered strokes in a 24x24 viewBox */
const opticalStroke = (s: number, bias = 0) => {
  const clamped = Math.max(11, Math.min(24, s));
  const targetPx = 1.28 + ((clamped - 11) / 13) * 0.34;
  const userStroke = (targetPx * 24) / clamped + bias;
  return Number(Math.min(2.45, Math.max(1.5, userStroke)).toFixed(2));
};

export const BookshelfIcon: React.FC<IconProps> = ({ size = 20, filled, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, filled ? 0.18 : -0.04);
  return (
    <BookOpen
      size={s}
      strokeWidth={stroke}
      fill={filled ? 'currentColor' : 'none'}
      fillOpacity={filled ? 0.14 : 0}
      className={svgClass(className)}
    />
  );
};

export const DiscoverIcon: React.FC<IconProps> = ({ size = 20, filled, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, filled ? 0.16 : -0.04);
  return (
    <Compass
      size={s}
      strokeWidth={stroke}
      fill={filled ? 'currentColor' : 'none'}
      fillOpacity={filled ? 0.12 : 0}
      className={svgClass(className)}
    />
  );
};

export const HeadphonesIcon: React.FC<IconProps> = ({ size = 20, filled, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, filled ? 0.16 : -0.04);
  const cupFillOpacity = filled ? (s <= 13 ? 0.88 : 0.22) : 0;
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <path d="M4 15v-3a8 8 0 0 1 16 0v3" />
      <rect
        x="3"
        y="13"
        width="4"
        height="7"
        rx="2"
        fill={filled ? 'currentColor' : 'none'}
        fillOpacity={cupFillOpacity}
      />
      <rect
        x="17"
        y="13"
        width="4"
        height="7"
        rx="2"
        fill={filled ? 'currentColor' : 'none'}
        fillOpacity={cupFillOpacity}
      />
    </svg>
  );
};

export const AgentSparkIcon: React.FC<IconProps> = ({ size = 20, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, -0.06);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <path
        d="M11.5 3.5C11.85 8.15 15.35 11.65 20 12C15.35 12.35 11.85 15.85 11.5 20.5C11.15 15.85 7.65 12.35 3 12C7.65 11.65 11.15 8.15 11.5 3.5Z"
        fill="currentColor"
        fillOpacity="0.14"
      />
      {s >= 16 ? (
        <path
          d="M19 3.2L19.65 5.35L21.8 6L19.65 6.65L19 8.8L18.35 6.65L16.2 6L18.35 5.35Z"
          fill="currentColor"
          stroke="none"
        />
      ) : (
        <circle cx="19" cy="5.5" r="1.45" fill="currentColor" stroke="none" />
      )}
    </svg>
  );
};

export const PlayIcon: React.FC<IconProps> = ({ size = 18, className }) => {
  const s = snap(size);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="currentColor"
      stroke="none"
      className={className ? `crisp-svg icon-play ${className}` : 'crisp-svg icon-play'}
    >
      <path d="M7.8 4.65C6.9 4.12 5.75 4.77 5.75 5.82V18.18C5.75 19.23 6.9 19.88 7.8 19.35L18.65 13.17C19.55 12.65 19.55 11.35 18.65 10.83L7.8 4.65Z" />
    </svg>
  );
};

export const PauseIcon: React.FC<IconProps> = ({ size = 18, className }) => {
  const s = snap(size);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="currentColor"
      stroke="none"
      className={svgClass(className)}
    >
      <rect x="6" y="4.5" width="4.2" height="15" rx="1.6" />
      <rect x="13.8" y="4.5" width="4.2" height="15" rx="1.6" />
    </svg>
  );
};

export const BookOpenIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <BookOpen size={s} strokeWidth={opticalStroke(s)} className={svgClass(className)} />;
};

export const ChevronDownIcon: React.FC<IconProps> = ({ size = 18, className }) => {
  const s = snap(size);
  return <ChevronDown size={s} strokeWidth={opticalStroke(s, 0.08)} className={svgClass(className)} />;
};

export const ChevronUpIcon: React.FC<IconProps> = ({ size = 18, className }) => {
  const s = snap(size);
  return <ChevronUp size={s} strokeWidth={opticalStroke(s, 0.08)} className={svgClass(className)} />;
};

export const ChevronRightIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <ChevronRight size={s} strokeWidth={opticalStroke(s, 0.06)} className={svgClass(className)} />;
};

export const ChevronLeftIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <ChevronLeft size={s} strokeWidth={opticalStroke(s)} className={svgClass(className)} />;
};

export const MoreIcon: React.FC<IconProps> = ({ size = 18, className }) => {
  const s = snap(size);
  return <Ellipsis size={s} strokeWidth={opticalStroke(s)} className={svgClass(className)} />;
};

export const CloseIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <X size={s} strokeWidth={opticalStroke(s, -0.04)} className={svgClass(className)} />;
};

export const ExpandIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <Maximize2 size={s} strokeWidth={opticalStroke(s, -0.1)} className={svgClass(className)} />;
};

export const CollapseIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <Minimize2 size={s} strokeWidth={opticalStroke(s, -0.1)} className={svgClass(className)} />;
};

export const LockIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, s <= 12 ? -0.18 : -0.06);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <rect
        x="4"
        y="11"
        width="16"
        height="10"
        rx="2.5"
        fill="currentColor"
        fillOpacity={s <= 12 ? 0.26 : 0.16}
      />
      <path d="M7.5 11V7.2a4.5 4.5 0 0 1 9 0V11" />
    </svg>
  );
};

export const UnlockIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, s <= 12 ? -0.18 : -0.06);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <rect x="4" y="11" width="16" height="10" rx="2.5" />
      <path d="M7.5 11V7.2a4.5 4.5 0 0 1 8.5-2" />
    </svg>
  );
};

export const VolumeIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <Volume2 size={s} strokeWidth={opticalStroke(s)} className={svgClass(className)} />;
};

export const SkipPrevIcon: React.FC<IconProps> = ({ size = 20, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, -0.04);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <path d="M5.5 5.5v13" />
      <path
        d="M18.5 5.6L9.2 11.2a0.95 0.95 0 0 0 0 1.6l9.3 5.6a0.95 0.95 0 0 0 1.45-.8V6.4a0.95 0.95 0 0 0-1.45-.8Z"
        fill="currentColor"
        fillOpacity="0.15"
      />
    </svg>
  );
};

export const SkipNextIcon: React.FC<IconProps> = ({ size = 20, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, -0.04);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <path d="M18.5 5.5v13" />
      <path
        d="M5.5 5.6l9.3 5.6a0.95 0.95 0 0 1 0 1.6l-9.3 5.6A0.95 0.95 0 0 1 4.05 17.6V6.4A0.95 0.95 0 0 1 5.5 5.6Z"
        fill="currentColor"
        fillOpacity="0.15"
      />
    </svg>
  );
};

/* Crisp HTML-numeral + vector arc (eliminates blurry 6px SVG text) */
export const Rewind15Icon: React.FC<IconProps> = ({ size = 24, className }) => {
  const s = snap(size);
  return (
    <span className={`seek15-glyph ${className ?? ''}`} style={{ width: s, height: s }}>
      <RotateCcw size={s} strokeWidth={opticalStroke(s, -0.05)} className="crisp-svg" />
      <span className="seek15-glyph__num">15</span>
    </span>
  );
};

export const Forward15Icon: React.FC<IconProps> = ({ size = 24, className }) => {
  const s = snap(size);
  return (
    <span className={`seek15-glyph ${className ?? ''}`} style={{ width: s, height: s }}>
      <RotateCw size={s} strokeWidth={opticalStroke(s, -0.05)} className="crisp-svg" />
      <span className="seek15-glyph__num">15</span>
    </span>
  );
};

export const TimerIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <Timer size={s} strokeWidth={opticalStroke(s, -0.06)} className={svgClass(className)} />;
};

export const QueueIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, -0.06);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <path d="M4 7h11" />
      <path d="M4 12h8" />
      <path d="M4 17h7" />
      <path d="M19.5 16.5V8.2l2 .6" />
      <circle cx="17.3" cy="16.6" r="2.2" fill="currentColor" stroke="none" />
    </svg>
  );
};

export const CastUsersIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <Users size={s} strokeWidth={opticalStroke(s, -0.12)} className={svgClass(className)} />;
};

export const SendIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <ArrowUp size={s} strokeWidth={opticalStroke(s, 0.15)} className={svgClass(className)} />;
};

export const RefreshIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <RefreshCw size={s} strokeWidth={opticalStroke(s)} className={svgClass(className)} />;
};

export const SearchIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <Search size={s} strokeWidth={opticalStroke(s)} className={svgClass(className)} />;
};

export const ImportIcon: React.FC<IconProps> = ({ size = 16, className }) => {
  const s = snap(size);
  return <Download size={s} strokeWidth={opticalStroke(s)} className={svgClass(className)} />;
};

export const BookmarkIcon: React.FC<IconProps> = ({ size = 16, filled, className }) => {
  const s = snap(size);
  return (
    <Bookmark
      size={s}
      strokeWidth={opticalStroke(s, filled ? 0.08 : -0.04)}
      fill={filled ? 'currentColor' : 'none'}
      fillOpacity={filled ? 0.24 : 0}
      className={svgClass(className)}
    />
  );
};

export const TocIcon: React.FC<IconProps> = ({ size = 17, className }) => {
  const s = snap(size);
  return <List size={s} strokeWidth={opticalStroke(s, -0.04)} className={svgClass(className)} />;
};

export const AutoScrollIcon: React.FC<IconProps> = ({ size = 17, className }) => {
  const s = snap(size);
  const stroke = opticalStroke(s, -0.04);
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={svgClass(className)}
    >
      <rect x="6" y="3.5" width="12" height="17" rx="6" fill="currentColor" fillOpacity="0.10" />
      <path d="M12 7.5v5.5" />
      <path d="M9.5 11.5L12 14l2.5-2.5" />
      <path d="M10.2 16.5L12 18.2l1.8-1.7" />
    </svg>
  );
};

export const TypographyIcon: React.FC<IconProps> = ({ size = 17, className }) => {
  const s = snap(size);
  return <Type size={s} strokeWidth={opticalStroke(s, -0.06)} className={svgClass(className)} />;
};

export const MoonIcon: React.FC<IconProps> = ({ size = 17, className }) => {
  const s = snap(size);
  return (
    <Moon
      size={s}
      strokeWidth={opticalStroke(s, -0.04)}
      fill="currentColor"
      fillOpacity="0.12"
      className={svgClass(className)}
    />
  );
};

export const SunIcon: React.FC<IconProps> = ({ size = 17, className }) => {
  const s = snap(size);
  return <Sun size={s} strokeWidth={opticalStroke(s, -0.04)} className={svgClass(className)} />;
};

export const MinusIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <Minus size={s} strokeWidth={opticalStroke(s, 0.06)} className={svgClass(className)} />;
};

export const PlusIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <Plus size={s} strokeWidth={opticalStroke(s, 0.06)} className={svgClass(className)} />;
};

export const CheckIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <Check size={s} strokeWidth={opticalStroke(s, 0.14)} className={svgClass(className)} />;
};

export const SortOrderIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <ArrowUpDown size={s} strokeWidth={opticalStroke(s, -0.04)} className={svgClass(className)} />;
};

export const HighlighterIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <Highlighter size={s} strokeWidth={opticalStroke(s, -0.06)} className={svgClass(className)} />;
};

export const CopyIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <Copy size={s} strokeWidth={opticalStroke(s, -0.06)} className={svgClass(className)} />;
};

export const TrashIcon: React.FC<IconProps> = ({ size = 14, className }) => {
  const s = snap(size);
  return <Trash2 size={s} strokeWidth={opticalStroke(s, -0.06)} className={svgClass(className)} />;
};

/* Animated 4-bar integer-snapped acoustic waveform */
export const WaveBars: React.FC<{ active?: boolean; compact?: boolean }> = ({
  active = true,
  compact = false,
}) => (
  <span
    className={['wave-bars', active ? 'is-active' : '', compact ? 'is-compact' : '']
      .filter(Boolean)
      .join(' ')}
    aria-hidden="true"
  >
    <span />
    <span />
    <span />
    <span />
  </span>
);

/* Bespoke Literary Edition Book Cover */
export const BookCover: React.FC<{
  book: BookItem;
  size?: 'mini' | 'disc' | 'xs' | 'sm' | 'md' | 'shelf';
}> = ({ book, size = 'md' }) => {
  const { bgFrom, bgTo, accent, motif } = book.coverTheme;
  const isCompact = size === 'mini' || size === 'xs' || size === 'disc' || size === 'sm';
  const sw = size === 'mini' ? 2.2 : isCompact ? 1.65 : 1.1;
  return (
    <div
      className={`book-cover book-cover--${size}`}
      style={{
        background: `linear-gradient(160deg, ${bgFrom} 0%, ${bgTo} 100%)`,
      }}
    >
      <svg
        className="book-cover__art"
        viewBox={isCompact ? '12 38 96 96' : '0 0 120 168'}
        preserveAspectRatio="xMidYMid slice"
        aria-hidden="true"
      >
        {motif === 'mysteries' && (
          <g transform={isCompact ? 'translate(0 -8)' : 'translate(0 6)'}>
            <circle cx="60" cy="92" r="33" stroke={accent} strokeOpacity="0.34" strokeWidth={sw} fill="none" />
            <circle cx="60" cy="92" r="21" stroke={accent} strokeOpacity="0.54" strokeWidth={sw * 0.9} strokeDasharray="3 3" fill="none" />
            <path d="M60 55 L65 81 L91 92 L65 103 L60 129 L55 103 L29 92 L55 81 Z" fill={accent} fillOpacity="0.18" stroke={accent} strokeOpacity="0.52" strokeWidth={sw * 0.85} />
            <circle cx="60" cy="92" r="4.2" fill={accent} fillOpacity="0.84" />
          </g>
        )}
        {motif === 'teyvat' && (
          <g transform={isCompact ? 'translate(0 -14)' : undefined}>
            <circle cx="78" cy="76" r="19" fill={accent} fillOpacity="0.26" />
            <path d="M0 126 Q38 98 74 114 T120 102 L120 168 L0 168 Z" fill="#141E30" fillOpacity="0.46" />
            <path d="M0 142 Q50 118 98 134 L120 126 L120 168 L0 168 Z" fill="#0E1420" fillOpacity="0.60" />
            <path d="M78 96 L81.2 103.2 L88.5 106.5 L81.2 109.8 L78 117 L74.8 109.8 L67.5 106.5 L74.8 103.2 Z" fill={accent} fillOpacity="0.78" />
          </g>
        )}
        {motif === 'space' && (
          <g transform={isCompact ? 'translate(0 -8)' : 'translate(0 4)'}>
            <ellipse cx="60" cy="96" rx="42" ry="13.5" transform="rotate(-18 60 96)" stroke={accent} strokeOpacity="0.50" strokeWidth={sw} fill="none" />
            <circle cx="60" cy="96" r="16" fill={accent} fillOpacity="0.22" stroke={accent} strokeOpacity="0.62" strokeWidth={sw * 0.9} />
            <circle cx="32" cy="66" r="2.1" fill={accent} fillOpacity="0.78" />
            <circle cx="90" cy="72" r="1.8" fill={accent} fillOpacity="0.72" />
          </g>
        )}
        {motif === 'jiangnan' && (
          <g transform={isCompact ? 'translate(0 -14)' : undefined}>
            <circle cx="74" cy="74" r="17" fill={accent} fillOpacity="0.24" />
            <path d="M0 126 Q38 106 74 120 T120 112 L120 168 L0 168 Z" fill="#0F262A" fillOpacity="0.38" />
            <path d="M14 118 Q44 102 72 116 T108 108" stroke={accent} strokeOpacity="0.54" strokeWidth={sw} fill="none" strokeLinecap="round" />
            <path d="M12 132 Q56 118 108 132" stroke={accent} strokeOpacity="0.34" strokeWidth={sw * 0.85} fill="none" strokeLinecap="round" />
          </g>
        )}
        {motif === 'changan' && (
          <g transform={isCompact ? 'translate(0 -10)' : 'translate(0 6)'}>
            <rect x="28" y="60" width="64" height="64" rx="3" stroke={accent} strokeOpacity="0.38" strokeWidth={sw * 0.9} fill="none" />
            <path d="M28 92 H92 M60 60 V124" stroke={accent} strokeOpacity="0.20" strokeWidth={sw * 0.75} />
            <circle cx="60" cy="92" r="19" fill={accent} fillOpacity="0.20" stroke={accent} strokeOpacity="0.56" strokeWidth={sw * 0.95} />
            <path d="M36 124 L84 124" stroke={accent} strokeOpacity="0.50" strokeWidth={sw * 1.15} strokeLinecap="round" />
          </g>
        )}
        {motif === 'dune' && (
          <g transform={isCompact ? 'translate(0 -14)' : undefined}>
            <circle cx="60" cy="74" r="19" fill={accent} fillOpacity="0.28" />
            <path d="M0 120 Q44 96 86 118 L120 110 L120 168 L0 168 Z" fill={accent} fillOpacity="0.22" />
            <path d="M0 136 Q64 110 120 134 L120 168 L0 168 Z" fill="#151821" fillOpacity="0.52" />
            <path d="M6 120 Q44 96 86 118" stroke={accent} strokeOpacity="0.44" strokeWidth={sw * 0.85} fill="none" strokeLinecap="round" />
          </g>
        )}
      </svg>
      <div className="book-cover__spine" />
      {!isCompact && (
        <div className="book-cover__typo">
          <span className="book-cover__foil-line" style={{ background: accent }} />
          <div className="book-cover__title">{book.title}</div>
          {(size === 'shelf' || size === 'md') && (
            <div className="book-cover__author">{book.author}</div>
          )}
        </div>
      )}
    </div>
  );
};
