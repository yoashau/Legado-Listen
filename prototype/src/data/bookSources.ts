export interface SourceBook {
  title: string;
  author: string;
  url: string;
  format: 'txt' | 'epub';
}

export interface BookSource {
  id: string;
  name: string;
  enabled: boolean;
  url?: string;
  books: SourceBook[];
}

type Item = Record<string, unknown>;

function record(value: unknown): Item {
  return value && typeof value === 'object' && !Array.isArray(value) ? value as Item : {};
}

function text(value: unknown) {
  return typeof value === 'string' ? value.trim() : '';
}

function titleOf(value: unknown) {
  return text(value) || Object.values(record(value)).map(text).find(Boolean) || '';
}

function authorOf(value: unknown): string {
  if (Array.isArray(value)) return value.map(authorOf).filter(Boolean).join('、');
  return text(value) || titleOf(record(value).name);
}

export function sourceUrl(value: string, base?: string) {
  let url: URL;
  try { url = new URL(value, base); }
  catch { throw new Error('请输入完整的 HTTPS 地址'); }
  if (url.protocol !== 'https:' || url.username || url.password) throw new Error('书源和书籍链接须使用 HTTPS');
  url.hash = '';
  return url.href;
}

function bookFormat(type: string, url: string): SourceBook['format'] | undefined {
  const path = new URL(url).pathname;
  if (type.includes('application/epub+zip') || /\.epub$/i.test(path)) return 'epub';
  if (type.includes('text/plain') || /\.txt$/i.test(path)) return 'txt';
}

function makeBook(title: string, author: string, href: string, type: string, base?: string): SourceBook | undefined {
  if (!title || !href) return;
  try {
    const url = sourceUrl(href, base);
    const format = bookFormat(type, url);
    if (format) return { title: title.slice(0, 240), author: author.slice(0, 180), url, format };
  } catch {
    return;
  }
}

export function parseBookSource(raw: string, name: string, url?: string): { source: BookSource; skipped: number } {
  const books: SourceBook[] = [];
  let skipped = 0;
  const add = (book: SourceBook | undefined) => {
    if (!book || books.some((entry) => entry.url === book.url)) skipped++;
    else books.push(book);
  };

  if (raw.trimStart().startsWith('<')) {
    const document = new DOMParser().parseFromString(raw, 'application/xml');
    if (document.documentElement.localName !== 'feed' || document.querySelector('parsererror')) {
      throw new Error('无法识别 OPDS XML 书源');
    }
    const child = (node: Element, tag: string) => [...node.children].find((entry) => entry.localName === tag);
    name = child(document.documentElement, 'title')?.textContent?.trim() || name;
    for (const entry of Array.from(document.getElementsByTagNameNS('*', 'entry')).slice(0, 1000)) {
      const title = child(entry, 'title')?.textContent?.trim() ?? '';
      const author = child(entry, 'author');
      const authorName = author ? child(author, 'name')?.textContent?.trim() ?? '' : '';
      const links = [...entry.children].filter((node) => node.localName === 'link' && node.getAttribute('rel')?.split(' ').some((rel) => rel.endsWith('/acquisition') || rel.endsWith('/acquisition/open-access')));
      add(links.map((link) => makeBook(title, authorName, link.getAttribute('href') ?? '', link.getAttribute('type') ?? '', url)).find(Boolean));
    }
  } else {
    let json: Item;
    try { json = record(JSON.parse(raw)); }
    catch { throw new Error('无法解析书源 JSON'); }
    name = text(json.name) || titleOf(record(json.metadata).title) || name;
    if (Array.isArray(json.books)) {
      for (const item of json.books.slice(0, 1000)) {
        const book = record(item);
        add(makeBook(titleOf(book.title), authorOf(book.author), text(book.url), text(book.type), url));
      }
    } else {
      const publications = [
        ...(Array.isArray(json.publications) ? json.publications : []),
        ...(Array.isArray(json.groups) ? json.groups.flatMap((group) => {
          const items = record(group).publications;
          return Array.isArray(items) ? items : [];
        }) : []),
      ];
      for (const item of publications.slice(0, 1000)) {
        const book = record(item);
        const meta = record(book.metadata);
        const links = (Array.isArray(book.links) ? book.links : []).map(record);
        add(links.map((link) => makeBook(titleOf(meta.title), authorOf(meta.author), text(link.href), text(link.type), url)).find(Boolean));
      }
    }
  }

  if (!books.length) throw new Error('未找到可直接下载的 TXT 或 EPUB。支持书单 JSON 和 OPDS 目录。');
  return {
    source: { id: crypto.randomUUID(), name: name.trim().slice(0, 120) || '导入书源', enabled: true, url, books },
    skipped,
  };
}

async function download(url: string, maxSize: number) {
  const signal = AbortSignal.timeout(40_000);
  let response: Response;
  try {
    response = await fetch(sourceUrl(url), { credentials: 'omit', referrerPolicy: 'no-referrer', signal });
    sourceUrl(response.url);
  } catch {
    throw new Error('无法读取此地址，请确认书源可访问并允许浏览器跨域下载');
  }
  if (!response.ok || !response.body) throw new Error(`下载失败（HTTP ${response.status}）`);
  const stream = response.body.getReader();
  const chunks: Uint8Array<ArrayBuffer>[] = [];
  let size = 0;
  try {
    while (true) {
      const { done, value } = await stream.read();
      if (done) break;
      size += value.byteLength;
      if (size > maxSize) throw new Error('文件超过导入大小上限');
      chunks.push(new Uint8Array(value));
    }
  } finally {
    await stream.cancel().catch(() => {});
  }
  return new Blob(chunks);
}

export async function loadSource(rawUrl: string) {
  const url = sourceUrl(rawUrl);
  return parseBookSource(await (await download(url, 2_000_000)).text(), new URL(url).hostname, url);
}

export async function downloadSourceBook(book: SourceBook) {
  return new File([await download(book.url, 30_000_000)], book.title + '.' + book.format);
}
