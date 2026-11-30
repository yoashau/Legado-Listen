import { useCallback, useEffect, useEffectEvent, useRef, useState } from 'react';
import { readPreference, readStored, writePreference } from '../data/storage';

interface PlaybackOptions {
  positionKey: string;
  audioKey?: string;
  speed: number;
  playing: boolean;
  onStop: () => void;
  onEnded: () => void;
  onError: (message: string, missing?: boolean) => void;
}

export function useAudioPlayback({ positionKey, audioKey, speed, playing, onStop, onEnded, onError }: PlaybackOptions) {
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const [loaded, setLoaded] = useState<string | null>(null);
  const [time, setTime] = useState({ key: positionKey, seconds: readPreference(positionKey, 0) });
  const [audible, setAudible] = useState(false);
  const finish = useEffectEvent(onEnded);
  const reportError = useEffectEvent(onError);
  const stop = useEffectEvent(onStop);
  const position = time.key === positionKey ? time.seconds : readPreference(positionKey, 0);

  const seek = useCallback((seconds: number) => {
    const audio = audioRef.current;
    if (!Number.isFinite(seconds) || seconds < 0) return;
    const next = audio && Number.isFinite(audio.duration) ? Math.min(seconds, audio.duration) : seconds;
    if (audio && Number.isFinite(audio.duration)) audio.currentTime = next;
    writePreference(positionKey, next);
    setTime({ key: positionKey, seconds: next });
  }, [positionKey]);

  useEffect(() => {
    setLoaded(null);
    setAudible(false);
    if (!audioKey) return;
    let cancelled = false;
    let url: string | undefined;
    let audio: HTMLAudioElement | undefined;
    void readStored<Blob>(audioKey).then((blob) => {
      if (cancelled) return;
      if (!blob) {
        reportError('本地音频已丢失，请重新合成这一章', true);
        return;
      }
      url = URL.createObjectURL(blob);
      const player = new Audio(url);
      audioRef.current = audio = player;
      let lastSaved = -1;
      player.onloadedmetadata = () => {
        const resumeAt = readPreference(positionKey, 0);
        player.currentTime = resumeAt >= player.duration ? player.duration : Math.max(0, resumeAt);
        setLoaded(audioKey);
      };
      player.ontimeupdate = () => {
        setTime({ key: positionKey, seconds: player.currentTime });
        const second = Math.floor(player.currentTime);
        if (lastSaved !== second) {
          lastSaved = second;
          writePreference(positionKey, player.currentTime);
        }
      };
      player.onended = () => {
        setAudible(false);
        finish();
      };
      player.onplaying = () => setAudible(true);
      player.onpause = () => {
        writePreference(positionKey, player.currentTime);
        setAudible(false);
      };
      player.onerror = () => reportError('音频播放失败，请重新合成这一章', true);
    }).catch(() => {
      if (!cancelled) reportError('无法读取本地音频');
    });
    return () => {
      cancelled = true;
      if (audio) {
        if (audio.readyState >= HTMLMediaElement.HAVE_METADATA) writePreference(positionKey, audio.currentTime);
        audio.onloadedmetadata = audio.ontimeupdate = audio.onended = null;
        audio.onplaying = audio.onpause = audio.onerror = null;
        audio.pause();
        audio.removeAttribute('src');
        audio.load();
      }
      audioRef.current = null;
      if (url) URL.revokeObjectURL(url);
    };
  }, [audioKey, positionKey]);

  useEffect(() => {
    const audio = audioRef.current;
    if (!audio || !loaded || loaded !== audioKey) return;
    audio.playbackRate = speed;
    if (!playing) {
      audio.pause();
      return;
    }
    if (!audio.paused) return;
    let cancelled = false;
    audio.play().catch(() => {
      if (!cancelled) reportError('点击播放可继续收听');
    });
    return () => { cancelled = true; };
  }, [audioKey, loaded, playing, speed]);

  useEffect(() => {
    const pause = () => stop();
    window.addEventListener('legado:audition', pause);
    return () => window.removeEventListener('legado:audition', pause);
  }, []);

  return { position, seek, audible };
}
