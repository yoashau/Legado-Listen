import React, { useRef } from 'react';

interface OpticalSliderProps {
  value: number;
  min: number;
  max: number;
  step?: number;
  ariaLabel: string;
  ariaValueText?: string;
  disabled?: boolean;
  onChange: (value: number) => void;
}

export const OpticalSlider: React.FC<OpticalSliderProps> = ({
  value,
  min,
  max,
  step = 1,
  ariaLabel,
  ariaValueText,
  disabled = false,
  onChange,
}) => {
  const trackRef = useRef<HTMLDivElement>(null);
  const draggingPointerIdRef = useRef<number | null>(null);

  const safeSpan = Math.max(0.0001, max - min);
  const clamped = Math.max(min, Math.min(max, value));
  const pct = ((clamped - min) / safeSpan) * 100;

  const commitFromClientX = (clientX: number) => {
    if (disabled || !trackRef.current) return;
    const rect = trackRef.current.getBoundingClientRect();
    if (rect.width <= 0) return;
    const ratio = Math.max(0, Math.min(1, (clientX - rect.left) / rect.width));
    const raw = min + ratio * (max - min);
    const snapped = Math.round((raw - min) / step) * step + min;
    const decimals = step < 1 ? String(step).split('.')[1]?.length ?? 1 : 0;
    const next = Number(Math.max(min, Math.min(max, snapped)).toFixed(decimals));
    if (next !== clamped) onChange(next);
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (disabled || (e.pointerType === 'mouse' && e.button !== 0)) return;
    e.stopPropagation();
    draggingPointerIdRef.current = e.pointerId;
    e.currentTarget.setPointerCapture?.(e.pointerId);
    commitFromClientX(e.clientX);
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (draggingPointerIdRef.current !== e.pointerId) return;
    commitFromClientX(e.clientX);
  };

  const handlePointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    if (draggingPointerIdRef.current === e.pointerId) {
      draggingPointerIdRef.current = null;
    }
    if (e.currentTarget.hasPointerCapture?.(e.pointerId)) {
      e.currentTarget.releasePointerCapture?.(e.pointerId);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLDivElement>) => {
    if (disabled) return;
    const bigStep = step * 5;
    let next: number | null = null;
    if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') next = clamped - step;
    else if (e.key === 'ArrowRight' || e.key === 'ArrowUp') next = clamped + step;
    else if (e.key === 'PageDown') next = clamped - bigStep;
    else if (e.key === 'PageUp') next = clamped + bigStep;
    else if (e.key === 'Home') next = min;
    else if (e.key === 'End') next = max;

    if (next !== null) {
      e.preventDefault();
      const decimals = step < 1 ? String(step).split('.')[1]?.length ?? 1 : 0;
      onChange(Number(Math.max(min, Math.min(max, next)).toFixed(decimals)));
    }
  };

  return (
    <div
      ref={trackRef}
      className="optical-scrubber__hit"
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerUp}
      onPointerCancel={handlePointerUp}
      onLostPointerCapture={handlePointerUp}
      onKeyDown={handleKeyDown}
      role="slider"
      aria-label={ariaLabel}
      aria-valuemin={min}
      aria-valuemax={max}
      aria-valuenow={clamped}
      aria-valuetext={ariaValueText}
      aria-disabled={disabled || undefined}
      tabIndex={disabled ? -1 : 0}
    >
      <div className="optical-scrubber__rail lg-well">
        <div
          className="optical-scrubber__fill"
          style={{
            width: pct <= 0.1 ? '0%' : `clamp(8px, calc(${pct}% + 2px), 100%)`,
          }}
        />
      </div>
      <span
        className="optical-scrubber__knob lg-droplet"
        style={{ left: `clamp(7px, ${pct}%, calc(100% - 7px))` }}
      />
    </div>
  );
};
