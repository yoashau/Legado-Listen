import type { BookItem, ColorMode, VoiceAlternative } from './mockData';
import { getBookCast } from './bookCasting';
import { findActiveSynthesisBook } from './chapterQueue';

export type SearchMode = 'direct' | 'ai';
export type CastFocus = 'voices' | 'progress' | 'resume';

export type AgentTool =
  | { view: 'settings'; section?: 'ai' | 'preferences' }
  | { view: 'cast-picker' | 'sources' | 'tasks' }
  | { view: 'book-details'; bookId: string }
  | { view: 'cast'; bookId: string; focus?: CastFocus; charId?: string; chapterIndex?: number }
  | { view: 'book-search'; mode: SearchMode; query: string };

export interface AgentReply {
  reply: string;
  action?: { label: string; tool: AgentTool };
  preference?: ColorMode;
  readerFontDelta?: number;
  voices?: VoiceAlternative[];
}

export const AGENT_COMMANDS = [
  { view: 'cast', label: '配音', alias: 'cast' },
  { view: 'book-search', label: '找书', alias: 'search' },
  { view: 'settings', label: '设置', alias: 'settings' },
] as const;

export type CommandView = typeof AGENT_COMMANDS[number]['view'];

export function getCastShortcut(prefix?: string): CastFocus | undefined {
  if (!prefix) return undefined;
  if (['声线', 'voice'].some((command) => command.startsWith(prefix))) return 'voices';
  if (['续跑', 'resume'].some((command) => command.startsWith(prefix))) return 'resume';
  if ('进度'.startsWith(prefix)) return 'progress';
}

export function getCommandTool(view: CommandView, book?: BookItem, focus?: CastFocus, speakerId?: string): AgentTool {
  if (view === 'cast') return book ? { view, bookId: book.id, focus, charId: speakerId } : { view: 'cast-picker' };
  if (view === 'book-search') return { view, mode: 'direct', query: '' };
  return { view };
}

function matchCharacter(cast: BookItem['cast'], text: string) {
  let matched: BookItem['cast'][number] | undefined;
  let matchLength = 1;
  for (const ch of cast) {
    const names = [ch.name, ...ch.name.split(/[·\s]+/), ...(ch.aliases?.split(/[/、,\s]+/) ?? [])];
    for (const name of names) {
      const token = name.trim();
      if (token.length > matchLength && text.includes(token)) {
        matched = ch;
        matchLength = token.length;
      }
    }
  }
  return matched;
}

export function resolveAgentIntent(text: string, books: BookItem[], contextBook?: BookItem): AgentReply {
  const biggerFont = /字号大|字体大|调大字|放大字|大一点/.test(text);
  const smallerFont = /字号小|字体小|调小字|缩小字|小一点/.test(text);
  if ((biggerFont || smallerFont) && /字/.test(text)) {
    const delta = biggerFont ? 2 : -2;
    return {
      reply: biggerFont
        ? '已将阅读正文字号调大 2pt，你可以随时在排版面板里微调或恢复默认。'
        : '已将阅读正文字号调小 2pt，你可以随时在排版面板里微调。',
      readerFontDelta: delta,
    };
  }

  if (/OpenRouter|API[\s-]*(?:密钥|key|设置)|AI[\s-]*设置|模型(?:设置|配置)|怎么.*(?:密钥|API)/i.test(text)) {
    return { reply: '在设置里粘贴 OpenRouter API 密钥，然后保存或测试连接。', action: { label: '打开设置', tool: { view: 'settings' } } };
  }

  const dark = /深色|暗色|暗黑|夜间模式|暗一点/.test(text);
  const light = /浅色|亮色|日间模式|亮一点/.test(text);
  if (dark || light || /外观|玻璃|护眼/.test(text)) {
    const preference = dark ? 'dark' : light ? 'light' : undefined;
    return {
      reply: preference ? `现在用${dark ? '深色' : '浅色'}模式。` : '可以在这里切换浅色和深色。',
      preference,
      action: { label: '查看设置', tool: { view: 'settings', section: 'preferences' } },
    };
  }

  const quotedTitle = text.match(/[《「]([^》」]+)[》」]/)?.[1]?.trim();
  if (/推荐|找类似/.test(text)) {
    const keyword = quotedTitle ?? text.replace(/^(?:请|帮我)?(?:找类似|推荐)(?:几本|一些|一本)?/, '').replace(/小说[。？?]?$/, '').trim();
    return { reply: '可以查看匹配的书目。', action: { label: '查看书目', tool: { view: 'book-search', mode: 'ai', query: keyword } } };
  }

  const partialTitles = books.filter((book) => quotedTitle
    ? book.title.startsWith(quotedTitle)
    : /[：:]/.test(book.title) && text.includes(book.title.split(/[：:]/)[0]));
  const namedBook = books.find((book) => quotedTitle === book.title || text.includes(book.title))
    ?? (partialTitles.length === 1 ? partialTitles[0] : undefined)
    ?? (!quotedTitle && text.includes('提瓦特') ? books.find((book) => book.id === 'teyvat') : undefined);
  const query = text.match(/^(?:帮我|请)?(?:找一下|找找|找|搜索|搜一下|搜)\s*(.*)$/)?.[1];
  if (query !== undefined || (quotedTitle && !namedBook)) {
    const keyword = quotedTitle ?? (query === '书' ? '' : query?.trim() ?? '');
    return {
      reply: keyword ? `可以按「${keyword}」查书名或作者。` : '输入书名或作者就能搜书。',
      action: { label: keyword ? '查看搜索' : '打开找书', tool: { view: 'book-search', mode: 'direct', query: keyword } },
    };
  }

  const book = namedBook ?? contextBook;
  const wantsResume = /续跑|继续合成|中断|恢复/.test(text);
  if (wantsResume || /合成进度/.test(text)) {
    const target = namedBook ?? findActiveSynthesisBook(books) ?? contextBook;
    if (target) return {
      reply: `可以查看《${target.title}》的配音进度。`,
      action: { label: '查看进度', tool: { view: 'cast', bookId: target.id, focus: wantsResume ? 'resume' : 'progress' } },
    };
  }

  if (text === '新建配音' || (!book && /配音|声线|有声书|旁白/.test(text))) {
    return { reply: '先选一本想配音的书。', action: { label: '选择书籍', tool: { view: 'cast-picker' } } };
  }

  if (book && /声音|声线|旁白|男主|女主|音色|低沉/.test(text)) {
    const cast = getBookCast(book);
    const character = matchCharacter(cast, text)
      ?? (text.includes('旁白') ? cast.find((ch) => ch.roleType === 'narrator') : undefined)
      ?? cast.find((ch) => ch.id === 'klein' || ch.roleType === 'original' || ch.roleType === 'ip')
      ?? cast[0];
    const alternatives = character.alternatives.filter((voice) => voice.id !== character.voiceId);
    if (/低沉|低一点|低一些|低些/.test(text)) alternatives.sort((a, b) => a.toneHz - b.toneHz);
    const voices = alternatives.slice(0, 2);
    return {
      reply: voices.length > 0
        ? `《${book.title}》的${character.name}可以试试这${voices.length === 1 ? '个' : '两种'}声线。`
        : `可以在声线设置里查看《${book.title}》的${character.name}。`,
      action: { label: '调整声线', tool: { view: 'cast', bookId: book.id, focus: 'voices', charId: character.id } },
      voices,
    };
  }

  if (book && /配音|有声书|多人演绎|开始合成/.test(text)) {
    const index = Number(/第\s*(\d+)\s*章/.exec(text)?.[1]);
    const chapterIndex = index > 0 && index <= book.totalChapters ? index : undefined;
    return {
      reply: `可以为《${book.title}》选章节和角色声线，试听后再确认。`,
      action: { label: '打开配音', tool: { view: 'cast', bookId: book.id, chapterIndex } },
    };
  }

  return { reply: /你好|哈喽|嗨/.test(text)
    ? '你好。想找本书，还是聊聊怎么听这本？'
    : '可以告诉我你想找的书，或想调整哪本书的配音和声线。' };
}
