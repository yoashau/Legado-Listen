import { useCallback, useEffect, useRef, useState } from 'react';

export interface ToastState {
  id: number;
  msg: string;
  leaving: boolean;
}

export function useToast() {
  const [toast, setToast] = useState<ToastState | null>(null);
  const timerRef = useRef<number | null>(null);
  const exitTimerRef = useRef<number | null>(null);
  const idRef = useRef<number>(0);

  const showToast = useCallback((msg: string) => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
    if (exitTimerRef.current !== null) {
      window.clearTimeout(exitTimerRef.current);
      exitTimerRef.current = null;
    }
    const id = ++idRef.current;
    setToast({ id, msg, leaving: false });
    timerRef.current = window.setTimeout(() => {
      timerRef.current = null;
      setToast((prev) => (prev && prev.id === id ? { ...prev, leaving: true } : prev));
      exitTimerRef.current = window.setTimeout(() => {
        exitTimerRef.current = null;
        setToast((prev) => (prev && prev.id === id ? null : prev));
      }, 180);
    }, 2200);
  }, []);

  useEffect(
    () => () => {
      if (timerRef.current !== null) window.clearTimeout(timerRef.current);
      if (exitTimerRef.current !== null) window.clearTimeout(exitTimerRef.current);
    },
    []
  );

  return { toast, showToast };
}
