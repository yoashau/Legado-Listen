import { useLayoutEffect, useRef, type MouseEvent, type PointerEvent, type RefObject } from 'react';
import { agentMotionEnabled } from './useAgentMotion';

export type SheetSnapMode = 'closed' | 'half' | 'full';

interface DragSession {
  pointerId: number;
  startY: number;
  startTime: number;
  startHeight: number;
  halfHeight: number;
  fullHeight: number;
  moved: boolean;
}

function resolveHalfHeight(sheet: HTMLElement, fullHeight: number, fallback: number): number {
  const raw = getComputedStyle(sheet).getPropertyValue('--sheet-half-height').trim();
  if (raw.endsWith('%')) {
    const pct = parseFloat(raw);
    if (Number.isFinite(pct) && pct > 0) return fullHeight * (pct / 100);
  }
  if (raw.endsWith('px')) {
    const px = parseFloat(raw);
    if (Number.isFinite(px) && px > 0) return Math.min(fullHeight, px);
  }
  return fallback;
}

export function animateSheetDismiss(
  sheet: HTMLElement | null,
  scrim: HTMLElement | null,
  onDone: () => void,
): Animation | null {
  if (!sheet || !scrim || !agentMotionEnabled() || typeof sheet.animate !== 'function') {
    onDone();
    return null;
  }
  const options = { duration: 200, easing: 'cubic-bezier(.35, 0, .65, 1)', fill: 'forwards' } as const;
  scrim.animate(
    [{ backgroundColor: getComputedStyle(scrim).backgroundColor }, { backgroundColor: 'transparent' }],
    options,
  );
  const exit = sheet.animate(
    [
      { transform: getComputedStyle(sheet).transform, opacity: 1 },
      { transform: 'translateY(36px)', opacity: 0 },
    ],
    options,
  );
  exit.onfinish = onDone;
  return exit;
}

export function useSheetDrag(
  mode: SheetSnapMode,
  sheetRef: RefObject<HTMLElement | null>,
  scrimRef: RefObject<HTMLDivElement | null>,
  onChangeMode: (mode: SheetSnapMode) => void,
  onDismiss: () => void,
  resetKey?: string,
) {
  const dragRef = useRef<DragSession | null>(null);
  const suppressClickRef = useRef(false);
  const restHalfHeightRef = useRef<number | null>(null);
  const prevResetKeyRef = useRef<string | undefined>(resetKey);

  useLayoutEffect(() => {
    const resetChanged = prevResetKeyRef.current !== resetKey;
    prevResetKeyRef.current = resetKey;
    if (mode !== 'closed' && !resetChanged) return;

    dragRef.current = null;
    suppressClickRef.current = false;
    restHalfHeightRef.current = null;
    const sheet = sheetRef.current;
    if (sheet) {
      delete sheet.dataset.dragging;
      sheet.style.removeProperty('--sheet-drag-height');
    }
  }, [mode, resetKey, sheetRef]);

  const start = (event: PointerEvent<HTMLButtonElement>) => {
    const sheet = sheetRef.current;
    const fullHeight = scrimRef.current?.clientHeight;
    if (dragRef.current || !sheet || !fullHeight || !event.isPrimary || event.button !== 0) return;

    suppressClickRef.current = false;
    const currentHeight = sheet.getBoundingClientRect().height;
    if (mode === 'half') {
      restHalfHeightRef.current = currentHeight;
    }
    const halfHeight =
      mode === 'half'
        ? currentHeight
        : restHalfHeightRef.current ?? resolveHalfHeight(sheet, fullHeight, fullHeight * 0.68);

    dragRef.current = {
      pointerId: event.pointerId,
      startY: event.clientY,
      startTime: event.timeStamp,
      startHeight: currentHeight,
      halfHeight,
      fullHeight,
      moved: false,
    };
    event.currentTarget.setPointerCapture(event.pointerId);
  };

  const move = (event: PointerEvent<HTMLButtonElement>) => {
    const drag = dragRef.current;
    const sheet = sheetRef.current;
    if (!drag || drag.pointerId !== event.pointerId || !sheet) return;

    const delta = event.clientY - drag.startY;
    if (!drag.moved) {
      if (Math.abs(delta) < 6) return;
      drag.moved = true;
      sheet.dataset.dragging = 'true';
    }
    const minHeight = mode === 'full' ? drag.halfHeight : drag.halfHeight * 0.4;
    const height = Math.min(drag.fullHeight, Math.max(minHeight, drag.startHeight - delta));
    sheet.style.setProperty('--sheet-drag-height', `${height}px`);
  };

  const finish = (event: PointerEvent<HTMLButtonElement>, cancelled = false) => {
    const drag = dragRef.current;
    const sheet = sheetRef.current;
    if (!drag || drag.pointerId !== event.pointerId || !sheet) return;

    dragRef.current = null;
    if (!drag.moved) return;
    suppressClickRef.current = true;
    // Keep the last drag position as the start of the CSS snap transition.
    sheet.getBoundingClientRect();
    delete sheet.dataset.dragging;

    const delta = event.clientY - drag.startY;
    const distance = Math.abs(delta);
    const duration = Math.max(1, event.timeStamp - drag.startTime);
    const threshold = Math.min(90, Math.max(45, drag.startHeight * 0.11));
    const committed = !cancelled && (distance >= threshold || (distance >= 24 && distance / duration > 0.55));

    if (committed && delta > 0 && mode === 'half') {
      onDismiss();
      return;
    }
    if (committed && delta < 0 && mode === 'half') onChangeMode('full');
    if (committed && delta > 0 && mode === 'full') onChangeMode('half');
    sheet.style.removeProperty('--sheet-drag-height');
    // Clear suppressClickRef on next macrotask in case pointerup occurred outside target (no trailing click).
    window.setTimeout(() => {
      suppressClickRef.current = false;
    }, 0);
  };

  return {
    onPointerDown: start,
    onPointerMove: move,
    onPointerUp: finish,
    onPointerCancel: (event: PointerEvent<HTMLButtonElement>) => finish(event, true),
    onLostPointerCapture: (event: PointerEvent<HTMLButtonElement>) => finish(event, true),
    onClick: (event: MouseEvent<HTMLButtonElement>) => {
      if (event.detail !== 0 && suppressClickRef.current) {
        suppressClickRef.current = false;
        event.stopPropagation();
        return;
      }
      onChangeMode(mode === 'half' ? 'full' : 'half');
    },
  };
}
