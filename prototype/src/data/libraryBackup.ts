import type { BookItem, ColorMode } from './mockData';
import type { BookSource } from './bookSources';
import { PAPER_THEMES, type ReaderBookmark, type ReaderHighlight, type ReaderSettings } from './readerContent';
import { PLAY_SPEEDS } from './agentOperations';
import { bookWithoutAudio } from './chapterQueue';

export interface LibraryBackup {
  format: 'legado-library';
  version: 1;
  books: BookItem[];
  sources: BookSource[];
  gutenberg: boolean;
  bookmarks: ReaderBookmark[];
  highlights: ReaderHighlight[];
  settings: ReaderSettings;
  mode: ColorMode;
  readingPositions: Record<string, number>;
  speed: number;
}

export function makeBackup(values: Omit<LibraryBackup, 'format' | 'version'>): LibraryBackup {
  return { format: 'legado-library', version: 1, ...values, books: values.books.map(bookWithoutAudio) };
}

const isObject = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value);
const isText = (value: unknown) => typeof value === 'string';
const finite = (value: unknown) => typeof value === 'number' && Number.isFinite(value);
const fields = (value: unknown, keys: string[], predicate: (value: unknown) => boolean) =>
  isObject(value) && keys.every((key) => predicate(value[key]));
const validList = (value: unknown, predicate: (item: unknown) => boolean) => Array.isArray(value) && value.every(predicate);
const optionalText = (value: unknown) => value === undefined || isText(value);
const https = (value: unknown) => typeof value === 'string' && /^https:\/\//i.test(value);

function checkBook(item: unknown): boolean {
  if (!isObject(item)) return false;
  const cast = validList(item.cast, (role) => isObject(role)
    && fields(role, ['id', 'name', 'roleType', 'roleLabel', 'voiceId', 'voiceName', 'voiceDesc'], isText)
    && optionalText(role.aliases) && typeof role.locked === 'boolean' && finite(role.toneHz) && validList(role.cadence, finite)
    && validList(role.alternatives, (voice) => isObject(voice)
      && fields(voice, ['id', 'name', 'styleSummary'], isText)
      && finite(voice.toneHz) && validList(voice.cadence, finite)));
  return fields(item, ['id', 'title', 'author', 'sourceLabel', 'sourceType', 'currentChapterTitle', 'lastActiveText'], isText)
    && fields(item, ['currentChapterIndex', 'totalChapters', 'readPercent'], finite)
    && Number.isInteger(item.totalChapters) && Number(item.totalChapters) > 0 && Number(item.totalChapters) <= 10000
    && (item.sourceUrl === undefined || https(item.sourceUrl))
    && fields(item.coverTheme, ['bgFrom', 'bgTo', 'accent', 'auraPrimary', 'auraSecondary', 'motif'], isText)
    && cast
    && validList(item.chapters, (chapter) => isObject(chapter)
      && fields(chapter, ['index', 'durationSec', 'wordCount'], finite) && isText(chapter.title)
      && Number.isInteger(chapter.index) && Number(chapter.index) >= 1 && Number(chapter.index) <= Number(item.totalChapters)
      && (chapter.paragraphs === undefined || validList(chapter.paragraphs, isText)));
}

function checkSource(item: unknown): boolean {
  return isObject(item) && fields(item, ['id', 'name'], isText) && typeof item.enabled === 'boolean'
    && (item.url === undefined || https(item.url))
    && validList(item.books, (book) => isObject(book) && fields(book, ['title', 'author'], isText)
      && https(book.url) && (book.format === 'txt' || book.format === 'epub'));
}

function checkMark(item: unknown): boolean {
  return fields(item, ['id', 'bookId', 'chapterTitle', 'createdAt'], isText)
    && fields(item, ['chapterIndex', 'paragraphIndex'], finite);
}

export async function readLibraryBackup(file: File): Promise<LibraryBackup> {
  let value: unknown;
  try { value = JSON.parse(await file.text()); }
  catch { throw new Error('备份文件无法读取'); }
  const preferences = isObject(value) && isObject(value.settings) ? value.settings : {};
  if (!isObject(value) || value.format !== 'legado-library' || value.version !== 1 ||
      !validList(value.books, checkBook) || !validList(value.sources, checkSource) ||
      !validList(value.bookmarks, (item) => checkMark(item) && fields(item, ['excerpt'], isText) && fields(item, ['scrollRatio'], finite)) ||
      !validList(value.highlights, (item) => checkMark(item) && fields(item, ['text'], isText)) ||
      !fields(value.settings, ['fontSize', 'lineHeight', 'brightness', 'autoScrollSpeed'], finite) ||
      !['serif', 'sans', 'kai'].includes(String(preferences.fontFamily)) ||
      !['narrow', 'standard', 'wide'].includes(String(preferences.margin)) || typeof preferences.indent !== 'boolean' ||
      !PAPER_THEMES.some((theme) => theme.tone === 'light' && theme.id === preferences.lightPaper) ||
      !PAPER_THEMES.some((theme) => theme.tone === 'dark' && theme.id === preferences.darkPaper) ||
      typeof value.gutenberg !== 'boolean' || !PLAY_SPEEDS.some((speed) => value.speed === speed) ||
      (value.mode !== 'light' && value.mode !== 'dark') || !isObject(value.readingPositions) ||
      !Object.values(value.readingPositions).every(finite)) {
    throw new Error('文件不是可用的 Legado 书架备份');
  }
  const backup = value as unknown as LibraryBackup;
  return { ...backup, books: backup.books.map(bookWithoutAudio) };
}

export function mergeUnique<T extends { id: string }>(current: T[], incoming: T[]): T[] {
  const merged = new Map(current.map((item) => [item.id, item]));
  for (const item of incoming) {
    if (!merged.has(item.id)) merged.set(item.id, item);
  }
  return [...merged.values()];
}
