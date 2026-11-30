import { useCallback, useLayoutEffect, useRef } from 'react';

const arrivalEase = 'cubic-bezier(0.22, 1, 0.36, 1)';

export function agentMotionEnabled() {
  return !window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

export function useAgentMotion(scene: object, open: boolean) {
  const stageRef = useRef<HTMLDivElement>(null);
  const animationRef = useRef<Animation | null>(null);
  const arrivalRef = useRef<1 | -1 | null>(null);

  const cancelMotion = useCallback(() => {
    animationRef.current?.cancel();
    animationRef.current = null;
    arrivalRef.current = null;
    if (stageRef.current) stageRef.current.inert = false;
  }, []);

  const move = useCallback((direction: 1 | -1, commit: () => void) => {
    const stage = stageRef.current;
    if (!stage || !agentMotionEnabled() || typeof stage.animate !== 'function') {
      cancelMotion();
      commit();
      return;
    }
    const { transform, opacity } = getComputedStyle(stage);
    cancelMotion();
    stage.inert = true;
    const exit = stage.animate([
      { transform, opacity },
      { transform: `translateX(${-direction * 14}px)`, opacity: 0 },
    ], { duration: 105, easing: 'cubic-bezier(.4, 0, .76, .66)', fill: 'forwards' });
    animationRef.current = exit;
    exit.onfinish = () => {
      arrivalRef.current = direction;
      commit();
    };
  }, [cancelMotion]);

  useLayoutEffect(() => {
    const direction = arrivalRef.current;
    const stage = stageRef.current;
    if (direction === null || !stage) return;
    cancelMotion();
    animationRef.current = stage.animate([
      { transform: `translateX(${direction * 22}px)`, opacity: 0 },
      { transform: 'translateX(0)', opacity: 1 },
    ], { duration: 215, easing: arrivalEase, fill: 'backwards' });
  }, [scene, cancelMotion]);

  useLayoutEffect(() => {
    if (open) return cancelMotion;
  }, [open, cancelMotion]);

  return { stageRef, move, cancelMotion };
}
