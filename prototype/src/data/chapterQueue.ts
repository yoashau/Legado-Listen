import type { BookItem, ChapterItem, ChapterRange } from './mockData';

export interface BookSynthesisSummary {
  range: ChapterRange;
  total: number;
  completed: number;
  remaining: number;
  running: boolean;
  paused: boolean;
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
  const paused = Boolean(book.generationPaused && scheduled.length);
  const running = !paused && scope.some((ch) => ch.generationScheduled && ch.status !== 'ready');
  const remaining = scope.filter(
    (ch) => ch.status !== 'ready' && (paused || (ch.status !== 'generating' && !ch.generationScheduled))
  ).length;
  return {
    range,
    total: scope.length,
    completed,
    remaining,
    running,
    paused,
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
  return Array.from({ length: end - firstChapter + 1 }, (_, offset) => {
    const index = firstChapter + offset;
    const existing = known.get(index);
    if (existing) return existing;
    return {
      index,
      title: `第 ${index} 章`,
      durationSec: sample?.durationSec ?? 350,
      wordCount: sample?.wordCount ?? 3200,
      status: 'queued',
    };
  });
}

export function enqueueChapters(
  book: BookItem,
  requested: ChapterItem[]
): BookItem {
  const byIndex = new Map(book.chapters.map((chapter) => [chapter.index, chapter]));
  for (const chapter of requested) {
    if (chapter.status === 'ready' || chapter.generationScheduled) continue;
    byIndex.set(chapter.index, {
      ...chapter, status: 'queued', genPercent: 0, generationError: undefined, generationScheduled: true,
    });
  }
  return { ...book, chapters: [...byIndex.values()].sort((a, b) => a.index - b.index) };
}

export function bookWithoutAudio(book: BookItem): BookItem {
  return {
    ...book,
    audioReadyChapters: 0,
    hasMultiVoice: false,
    lastCastRange: undefined,
    generationPaused: undefined,
    listeningChapterIndex: undefined,
    chapters: book.chapters.map((chapter) => ({
      ...chapter,
      audioKey: undefined,
      cues: undefined,
      status: 'queued',
      genPercent: undefined,
      generationScheduled: false,
      generationError: undefined,
    })),
  };
}
