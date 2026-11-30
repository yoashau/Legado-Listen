import { useCallback, useEffect, useRef, useState } from 'react';
import { playVoiceAuditionPreview, stopVoiceAuditionPreview } from '../data/mockData';

export function useVoiceAudition() {
  const [auditioningId, setAuditioningId] = useState<string | null>(null);
  const timerRef = useRef<number | null>(null);

  const stopAudition = useCallback(() => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
    stopVoiceAuditionPreview();
    setAuditioningId(null);
  }, []);

  const triggerAudition = useCallback((id: string, toneHz: number, cadence: number[]) => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
    setAuditioningId((current) => {
      if (current === id) {
        stopVoiceAuditionPreview();
        return null;
      }
      playVoiceAuditionPreview(toneHz, cadence);
      timerRef.current = window.setTimeout(() => {
        timerRef.current = null;
        setAuditioningId((latest) => (latest === id ? null : latest));
      }, 1100);
      return id;
    });
  }, []);

  useEffect(
    () => () => {
      if (timerRef.current !== null) {
        window.clearTimeout(timerRef.current);
      }
      stopVoiceAuditionPreview();
    },
    []
  );

  return { auditioningId, triggerAudition, stopAudition };
}
