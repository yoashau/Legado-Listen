import { useRef, useState, type PointerEvent } from 'react';
import type { ChapterRange } from '../data/mockData';

type Endpoint = keyof ChapterRange;

interface ChapterRangeSliderProps {
  total: number;
  range: ChapterRange;
  cachedRanges?: ChapterRange[];
  onChange: (range: ChapterRange) => void;
}

interface RangeDrag {
  pointerId: number;
  endpoint: Endpoint | null;
  startX: number;
  offset: number;
}

export function ChapterRangeSlider({ total, range, cachedRanges, onChange }: ChapterRangeSliderProps) {
  const trackRef = useRef<HTMLDivElement>(null);
  const startRef = useRef<HTMLInputElement>(null);
  const endRef = useRef<HTMLInputElement>(null);
  const dragRef = useRef<RangeDrag | null>(null);
  const [activeEndpoint, setActiveEndpoint] = useState<Endpoint | null>(null);
  const position = (chapter: number) => (chapter - 1) / (total - 1);

  const updateEndpoint = (endpoint: Endpoint, chapter: number) => {
    const value = endpoint === 'start' ? Math.min(chapter, range.end) : Math.max(chapter, range.start);
    if (value !== range[endpoint]) onChange({ ...range, [endpoint]: value });
  };

  const activate = (endpoint: Endpoint) => {
    setActiveEndpoint(endpoint);
    const input = endpoint === 'start' ? startRef.current : endRef.current;
    input?.focus({ preventScroll: true });
  };

  const updateDrag = (clientX: number, drag: RangeDrag, track: DOMRect) => {
    if (drag.endpoint === null) {
      // When both thumbs coincide, movement reveals which endpoint to move.
      if (Math.abs(clientX - drag.startX) < 2) return;
      drag.endpoint = clientX < drag.startX ? 'start' : 'end';
      activate(drag.endpoint);
    }
    const fraction = Math.max(0, Math.min(1, (clientX - drag.offset - track.left) / track.width));
    updateEndpoint(drag.endpoint, 1 + Math.round(fraction * (total - 1)));
  };

  const handlePointerDown = (event: PointerEvent<HTMLDivElement>) => {
    if (dragRef.current || event.button !== 0) return;
    const track = trackRef.current?.getBoundingClientRect();
    if (!track?.width) return;
    const startX = track.left + position(range.start) * track.width;
    const endX = track.left + position(range.end) * track.width;
    const thumbRadius = (event.currentTarget.clientWidth - track.width) / 2;
    const nearStart = Math.abs(event.clientX - startX) <= thumbRadius;
    const nearEnd = Math.abs(event.clientX - endX) <= thumbRadius;
    const nearThumb = nearStart || nearEnd;
    const compactSpan = endX - startX < thumbRadius;
    const nearest: Endpoint = event.clientX <= (startX + endX) / 2 ? 'start' : 'end';
    const drag: RangeDrag = {
      pointerId: event.pointerId,
      endpoint: compactSpan && nearThumb ? null : nearest,
      startX: event.clientX,
      offset: nearThumb ? event.clientX - (nearest === 'start' ? startX : endX) : 0,
    };
    dragRef.current = drag;
    event.currentTarget.setPointerCapture(event.pointerId);
    if (drag.endpoint) activate(drag.endpoint);
    if (!nearThumb) updateDrag(event.clientX, drag, track);
  };

  const handlePointerMove = (event: PointerEvent<HTMLDivElement>) => {
    const drag = dragRef.current;
    if (drag?.pointerId !== event.pointerId) return;
    const track = trackRef.current?.getBoundingClientRect();
    if (track?.width) updateDrag(event.clientX, drag, track);
  };

  const finishDrag = (event: PointerEvent<HTMLDivElement>) => {
    if (dragRef.current?.pointerId !== event.pointerId) return;
    if (event.type === 'pointerup') handlePointerMove(event);
    dragRef.current = null;
    setActiveEndpoint(null);
  };

  return (
    <div className="cast-scope" style={{ '--range-start': `${position(range.start) * 100}%`, '--range-end': `${position(range.end) * 100}%` }}>
      <div className="cast-scope__slider" data-active={activeEndpoint ?? undefined}
        onPointerDown={handlePointerDown} onPointerMove={handlePointerMove}
        onPointerUp={finishDrag} onPointerCancel={finishDrag} onLostPointerCapture={finishDrag}>
        <div className="cast-scope__rail-frame" aria-hidden="true">
          <div className="cast-scope__track" ref={trackRef}>
            {cachedRanges?.map((seg) => (
              <div
                key={`${seg.start}-${seg.end}`}
                className="cast-scope__cached"
                style={{
                  '--seg-start': `${position(seg.start) * 100}%`,
                  '--seg-end': `${position(seg.end) * 100}%`,
                }}
              />
            ))}
          </div>
          <div className="cast-scope__capsule" data-single={range.start === range.end}>
            <span className="cast-scope__grip cast-scope__grip--start" />
            <span className="cast-scope__grip cast-scope__grip--end" />
          </div>
        </div>
        <input ref={startRef} type="range" min={1} max={total} value={range.start} data-endpoint="start"
          aria-label="起始章" aria-valuetext={`第 ${range.start} 章`}
          onChange={(event) => updateEndpoint('start', event.currentTarget.valueAsNumber)} />
        <input ref={endRef} type="range" min={1} max={total} value={range.end} data-endpoint="end"
          aria-label="结束章" aria-valuetext={`第 ${range.end} 章`}
          onChange={(event) => updateEndpoint('end', event.currentTarget.valueAsNumber)} />
      </div>
      <div className="cast-scope__values" aria-hidden="true" data-single={range.start === range.end}>
        <span className="cast-scope__start-value">{range.start}</span>
        {range.start !== range.end && <span className="cast-scope__end-value">{range.end}</span>}
      </div>
    </div>
  );
}
