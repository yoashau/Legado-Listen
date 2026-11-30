import type { BookItem, ChapterItem, ChapterRange } from './mockData';

export interface BookSynthesisSummary {
  range: ChapterRange;
  total: number;
  completed: number;
  remaining: number;
  running: boolean;
  finished: boolean;
}

export function getBookSynthesisSummary(book: BookItem): BookSynthesisSummary | null {
  const scheduled = book.chapters.filter((ch) => ch.generationScheduled);
  const range = book.lastCastRange
    ?? (scheduled.length > 0
      ? { start: scheduled[0].index, end: scheduled[scheduled.length - 1].index }
      : null);
  if (!range) return null;
  const scope = getChapterScope(book, range.end, range.start);
  if (!scope.length) return null;
  const completed = scope.filter((ch) => ch.status === 'ready').length;
  const running = scope.some((ch) => ch.generationScheduled && ch.status !== 'ready');
  const remaining = scope.filter(
    (ch) => ch.status !== 'ready' && ch.status !== 'generating' && !ch.generationScheduled
  ).length;
  return {
    range,
    total: scope.length,
    completed,
    remaining,
    running,
    finished: completed === scope.length,
  };
}

export function findActiveSynthesisBook(books: BookItem[]): BookItem | undefined {
  return books.find((book) => {
    const summary = getBookSynthesisSummary(book);
    return summary !== null && !summary.finished;
  });
}

export function getChapterScope(book: BookItem, lastChapter: number, firstChapter = 1): ChapterItem[] {
  const end = Math.min(lastChapter, book.totalChapters);
  if (!Number.isInteger(firstChapter) || !Number.isInteger(end) || firstChapter < 1 || end < firstChapter) return [];
  const known = new Map(book.chapters.map((chapter) => [chapter.index, chapter]));
  const sample = known.get(book.currentChapterIndex) ?? book.chapters[0];
  // Older fixtures store part of the cache as a count. Assign those entries to
  // the earliest chapters without explicit records, preserving named statuses.
  let implicitCache = book.audioReadyChapters - book.chapters.filter((c) => c.status === 'ready').length;
  const knownBeforeRange = Array.from(known.keys()).filter((index) => index > 0 && index < firstChapter).length;
  implicitCache -= firstChapter - 1 - knownBeforeRange;
  return Array.from({ length: end - firstChapter + 1 }, (_, offset) => {
    const index = firstChapter + offset;
    const existing = known.get(index);
    if (existing) return existing;
    const cached = implicitCache > 0;
    if (cached) implicitCache -= 1;
    return {
      index,
      title: `第 ${index} 章`,
      durationSec: sample?.durationSec ?? 350,
      wordCount: sample?.wordCount ?? 3200,
      status: cached ? 'ready' : 'queued',
    };
  });
}

export function enqueueChapters(
  book: BookItem,
  requested: ChapterItem[],
  preferredIndex?: number
): BookItem {
  const byIndex = new Map(book.chapters.map((chapter) => [chapter.index, chapter]));
  for (const chapter of requested) {
    byIndex.set(chapter.index, chapter.status === 'ready'
      ? chapter
      : {
          ...chapter,
          status: chapter.status === 'failed' ? 'queued' : chapter.status,
          generationScheduled: true,
        });
  }

  const chapters = [...byIndex.values()].sort((a, b) => a.index - b.index);
  const pending = chapters.filter((c) => c.generationScheduled && c.status === 'queued');
  const active = chapters.some((c) => c.generationScheduled && c.status === 'generating');
  const preferred = pending.find((c) => c.index === preferredIndex);
  const scopePlayable = requested.some((c) => c.status === 'ready' || c.status === 'generating');
  const next = active
    ? (!scopePlayable && preferredIndex !== undefined ? preferred : undefined)
    : preferred ?? pending[0];

  return {
    ...book,
    chapters: chapters.map((c) => c === next
      ? { ...c, status: 'generating', genPercent: book.hasMultiVoice ? 24 : 68 }
      : c),
  };
}

export function advanceChapterQueue(book: BookItem): BookItem {
  let completed = 0;
  let changed = false;
  let active = false;
  const chapters = book.chapters.map((chapter): ChapterItem => {
    if (!chapter.generationScheduled || chapter.status !== 'generating') return chapter;
    changed = true;
    const genPercent = Math.min(100, (chapter.genPercent ?? 24) + 12);
    if (genPercent === 100) {
      completed += 1;
      return { ...chapter, status: 'ready', genPercent, generationScheduled: false };
    }
    active = true;
    return { ...chapter, genPercent };
  });

  if (!active) {
    const nextIndex = chapters.findIndex((c) => c.generationScheduled && c.status === 'queued');
    if (nextIndex >= 0) {
      changed = true;
      chapters[nextIndex] = { ...chapters[nextIndex], status: 'generating', genPercent: 24 };
    }
  }

  return changed
    ? {
        ...book,
        chapters,
        audioReadyChapters: Math.min(book.totalChapters, book.audioReadyChapters + completed),
      }
    : book;
}
