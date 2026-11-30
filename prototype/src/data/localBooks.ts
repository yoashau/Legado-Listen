import { unzipSync } from 'fflate';
import { MOCK_BOOKS, type BookItem, type ChapterItem } from './mockData';
import { downloadCatalogBook, type CatalogBook } from './services';

const chapterHeading = /^(?:第\s*[\d零〇一二两三四五六七八九十百千万]+\s*[章节回卷部集](?:.{0,72})|chapter\s+[\dIVXLCDM]+(?:[. :—-].{0,72})?|(?:序章|楔子|引子|尾声|后记)(?:[：: ].{0,40})?)$/iu;

function buildBook(
  info: Pick<BookItem, 'id' | 'title' | 'author' | 'sourceLabel' | 'sourceType'>,
  sections: { title: string; paragraphs: string[] }[],
): BookItem {
  const chapters = sections.filter((item) => item.paragraphs.length > 0).map((item, i): ChapterItem => {
    const wordCount = item.paragraphs.reduce((count, p) => count + p.length, 0);
    return { ...item, index: i + 1, wordCount, status: 'queued', durationSec: Math.max(1, Math.ceil(wordCount / 5)) };
  });
  if (!chapters.length) throw new Error('文件里没有可读正文');
  return {
    ...info,
    coverTheme: MOCK_BOOKS[2].coverTheme,
    currentChapterIndex: 1,
    currentChapterTitle: chapters[0].title,
    totalChapters: chapters.length,
    readPercent: 0,
    audioReadyChapters: 0,
    hasMultiVoice: false,
    lastActiveText: '刚加入书架',
    chapters,
    cast: [],
  };
}

function decodeText(bytes: ArrayBuffer) {
  const [first, second] = new Uint8Array(bytes, 0, Math.min(2, bytes.byteLength));
  if (first === 0xff && second === 0xfe) return new TextDecoder('utf-16le').decode(bytes);
  if (first === 0xfe && second === 0xff) return new TextDecoder('utf-16be').decode(bytes);
  try {
    return new TextDecoder('utf-8', { fatal: true }).decode(bytes);
  } catch {
    return new TextDecoder('gb18030', { fatal: true }).decode(bytes);
  }
}

function splitText(text: string, wrapped: boolean) {
  const sections: { title: string; paragraphs: string[] }[] = [];
  let section = { title: '正文', paragraphs: [] as string[] };
  let lines: string[] = [];
  const flush = () => {
    if (lines.length) section.paragraphs.push(lines.join(' '));
    lines = [];
  };
  for (const raw of text.split(/\r\n?|\n/)) {
    const line = raw.trim();
    if (chapterHeading.test(line)) {
      flush();
      if (section.paragraphs.length) sections.push(section);
      section = { title: line, paragraphs: [] };
    } else if (!line) {
      flush();
    } else if (wrapped) {
      lines.push(line);
    } else {
      section.paragraphs.push(line);
    }
  }
  flush();
  if (section.paragraphs.length) sections.push(section);
  return sections;
}

function xml(contents: Uint8Array | undefined) {
  if (!contents) throw new Error('EPUB 缺少必要文件');
  const document = new DOMParser().parseFromString(new TextDecoder().decode(contents), 'application/xml');
  if (document.querySelector('parsererror')) throw new Error('EPUB 文件格式无效');
  return document;
}

function elements(root: Document | Element, name: string): Element[] {
  return [...root.getElementsByTagNameNS('*', name)];
}

function readEpub(bytes: ArrayBuffer) {
  let expandedBytes = 0;
  const files = unzipSync(new Uint8Array(bytes), {
    filter: (entry) => {
      if (!/\.(?:xml|opf|xhtml|html|htm)$/i.test(entry.name)) return false;
      expandedBytes += entry.originalSize;
      if (expandedBytes > 60_000_000) throw new Error('EPUB 正文解压后超过 60 MB');
      return true;
    },
  });
  const container = xml(files['META-INF/container.xml']);
  const packagePath = elements(container, 'rootfile')[0]?.getAttribute('full-path');
  if (!packagePath) throw new Error('EPUB 缺少目录');
  const book = xml(files[packagePath]);
  const manifest = new Map(elements(book, 'item').map((item) => [item.getAttribute('id'), item.getAttribute('href')]));
  const base = new URL('https://epub.invalid/' + packagePath);
  const sections: { title: string; paragraphs: string[] }[] = [];
  for (const item of elements(book, 'itemref')) {
    if (item.getAttribute('linear') === 'no') continue;
    const href = manifest.get(item.getAttribute('idref'));
    if (!href) continue;
    const url = new URL(href, base);
    if (url.origin !== base.origin) continue;
    const file = files[decodeURIComponent(url.pathname.slice(1))];
    if (!file) continue;
    const template = document.createElement('template');
    template.innerHTML = new TextDecoder().decode(file);
    const page = template.content;
    page.querySelectorAll('script, style, nav, svg, head, title, rt, rp').forEach((node) => node.remove());
    const heading = page.querySelector('h1, h2, h3, h4');
    const title = heading?.textContent?.trim() || `第 ${sections.length + 1} 节`;
    heading?.remove();
    const paragraphs: string[] = [];
    let text = '';
    const flush = () => {
      if (text.trim()) paragraphs.push(text.trim());
      text = '';
    };
    const visit = (node: Node) => {
      if (node.nodeType === Node.TEXT_NODE) {
        text += (node.textContent ?? '').replace(/\s+/g, ' ');
        return;
      }
      const block = node instanceof Element && node.matches('p, li, h1, h2, h3, h4, blockquote, pre, div, section, br, hr');
      if (block) flush();
      node.childNodes.forEach(visit);
      if (block) flush();
    };
    page.childNodes.forEach(visit);
    flush();
    if (paragraphs.length) sections.push({ title, paragraphs });
  }
  return {
    title: elements(book, 'title')[0]?.textContent?.trim(),
    author: elements(book, 'creator')[0]?.textContent?.trim() ?? '',
    sections,
  };
}

export async function readLocalBook(file: File): Promise<BookItem> {
  const extension = /\.(txt|epub)$/i.exec(file.name)?.[1]?.toLowerCase();
  if (!extension) throw new Error('请选择 TXT 或 EPUB 文件');
  if (file.size > 30_000_000) throw new Error('文件超过 30 MB');
  const bytes = await file.arrayBuffer();
  const id = 'local-' + crypto.randomUUID();
  const title = file.name.replace(/\.[^.]+$/, '').trim() || '未命名';
  if (extension === 'epub') {
    const parsed = readEpub(bytes);
    return buildBook({ id, title: parsed.title || title, author: parsed.author, sourceLabel: '本地 EPUB', sourceType: 'local-epub' }, parsed.sections);
  }
  return buildBook({ id, title, author: '', sourceLabel: '本地 TXT', sourceType: 'local-txt' }, splitText(decodeText(bytes), false));
}

export async function readCatalogBook(book: CatalogBook): Promise<BookItem> {
  let text = await downloadCatalogBook(book.id);
  text = text.replace(/^[\s\S]*?^\*{3}\s*START OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[^\n]*\n/im, '')
    .replace(/^\*{3}\s*END OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[\s\S]*/im, '');
  return buildBook({
    id: 'gutenberg-' + book.id,
    title: book.title,
    author: book.author,
    sourceLabel: '古腾堡计划',
    sourceType: 'source',
  }, splitText(text, true));
}
