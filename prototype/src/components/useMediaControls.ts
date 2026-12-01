import { useEffect, useEffectEvent } from 'react';
import type { PlaybackAction } from '../data/agentOperations';

export function useMediaControls(
  media: { title: string; artist: string; album: string; duration: number } | undefined,
  playing: boolean,
  position: number,
  speed: number,
  control: (action: PlaybackAction, seconds?: number) => void,
) {
  const apply = useEffectEvent(control);
  const title = media?.title;
  const artist = media?.artist;
  const album = media?.album;
  const duration = media?.duration;

  useEffect(() => {
    if (!navigator.mediaSession || !title) return;
    const session = navigator.mediaSession;
    if ('MediaMetadata' in window) session.metadata = new MediaMetadata({ title, artist, album });
    const handlers = [
      ['play', () => apply('play')], ['pause', () => apply('pause')], ['stop', () => apply('pause')],
      ['nexttrack', () => apply('next')], ['previoustrack', () => apply('previous')],
      ['seekto', (event: MediaSessionActionDetails) => apply('seek', event.seekTime)],
    ] as const;
    for (const [action, handler] of handlers) {
      try { session.setActionHandler(action, handler); } catch { /* Browser does not support this control. */ }
    }
    return () => {
      for (const [action] of handlers) {
        try { session.setActionHandler(action, null); } catch { /* Browser does not support this control. */ }
      }
      session.metadata = null;
      session.playbackState = 'none';
    };
  }, [title, artist, album]);

  useEffect(() => {
    if (!navigator.mediaSession || !duration || !title) return;
    navigator.mediaSession.playbackState = playing ? 'playing' : 'paused';
    navigator.mediaSession.setPositionState?.({ duration, playbackRate: speed, position: Math.max(0, Math.min(position, duration)) });
  }, [duration, title, playing, position, speed]);
}
