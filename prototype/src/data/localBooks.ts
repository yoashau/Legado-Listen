import { MOCK_BOOKS, type BookItem } from './mockData';

export async function readLocalBook(file: File): Promise<BookItem> {
  if (!/\.txt$/i.test(file.name)) throw new Error('请选择 TXT 文件');

  const bytes = await file.arrayBuffer();
  const [first, second] = new Uint8Array(bytes, 0, Math.min(2, bytes.byteLength));
  let text: string;
  if (first === 0xff && second === 0xfe) {
    text = new TextDecoder('utf-16le').decode(bytes);
  } else if (first === 0xfe && second === 0xff) {
    text = new TextDecoder('utf-16be').decode(bytes);
  } else {
    try {
      text = new TextDecoder('utf-8', { fatal: true }).decode(bytes);
    } catch {
      text = new TextDecoder('gb18030', { fatal: true }).decode(bytes);
    }
  }

  const paragraphs = text.split(/\r\n?|\n/).map((line) => line.trim()).filter(Boolean);
  if (!paragraphs.length) throw new Error('这份 TXT 里没有正文');
  const wordCount = paragraphs.join('').length;
  const title = file.name.slice(0, -4).trim() || '未命名';

  return {
    id: `local-${crypto.randomUUID()}`,
    title,
    author: '',
    sourceLabel: '本地 TXT',
    sourceType: 'local-txt',
    coverTheme: MOCK_BOOKS[2].coverTheme,
    currentChapterIndex: 1,
    currentChapterTitle: '正文',
    totalChapters: 1,
    readPercent: 0,
    audioReadyChapters: 0,
    hasMultiVoice: false,
    lastActiveText: '本地导入',
    chapters: [{ index: 1, title: '正文', status: 'queued', wordCount, durationSec: Math.max(30, Math.ceil(wordCount / 5)), paragraphs }],
    cast: [],
  };
}
