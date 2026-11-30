import { useCallback, useEffect, useRef, useState } from 'react';
import { auditionSpeech } from '../data/audiobook';
import type { VoiceAlternative } from '../data/mockData';
import { pcmToWave } from '../data/services';

export function useVoiceAudition(onError: (message: string) => void) {
  const [auditioningId, setAuditioningId] = useState<string | null>(null);
  const active = useRef<{ id: string; controller: AbortController; audio?: HTMLAudioElement; url?: string } | null>(null);

  const stopAudition = useCallback(() => {
    const current = active.current;
    active.current = null;
    current?.controller.abort();
    current?.audio?.pause();
    if (current?.url) URL.revokeObjectURL(current.url);
    setAuditioningId(null);
  }, []);

  const triggerAudition = useCallback(async (voice: VoiceAlternative) => {
    const repeat = active.current?.id === voice.id;
    stopAudition();
    if (repeat) return;

    const controller = new AbortController();
    active.current = { id: voice.id, controller };
    setAuditioningId(voice.id);
    try {
      const pcm = await auditionSpeech(voice, controller.signal);
      if (controller.signal.aborted) return;
      const url = URL.createObjectURL(pcmToWave([pcm]));
      const audio = new Audio(url);
      active.current = { id: voice.id, controller, audio, url };
      audio.onended = stopAudition;
      window.dispatchEvent(new Event('legado:audition'));
      await audio.play();
    } catch (error) {
      if (controller.signal.aborted) return;
      stopAudition();
      onError(error instanceof Error ? error.message : '无法播放这段试听');
    }
  }, [onError, stopAudition]);

  useEffect(() => stopAudition, [stopAudition]);
  return { auditioningId, triggerAudition, stopAudition };
}
