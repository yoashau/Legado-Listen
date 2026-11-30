import type { BookItem, ColorMode, VoiceAlternative } from './mockData';
import { getBookCast } from './bookCasting';
import { findActiveSynthesisBook } from './chapterQueue';

export type SearchMode = 'direct' | 'ai';
export type CastFocus = 'voices' | 'progress' | 'resume';

export type AgentTool =
  | { view: 'appearance' | 'cast-picker' }
  | { view: 'cast'; bookId: string; focus?: CastFocus; charId?: string }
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
  { view: 'appearance', label: '外观', alias: 'appearance' },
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

  const dark = /深色|暗色|暗黑|夜间模式|暗一点/.test(text);
  const light = /浅色|亮色|日间模式|亮一点/.test(text);
  if (dark || light || /外观|玻璃|护眼/.test(text)) {
    const preference = dark ? 'dark' : light ? 'light' : undefined;
    return {
      reply: preference ? `现在用${dark ? '深色' : '浅色'}模式。` : '可以在这里切换浅色和深色。',
      preference,
      action: { label: '查看外观', tool: { view: 'appearance' } },
    };
  }

  if (contextBook && /总结本章|本章剧情|剧情摘要|回忆前文/.test(text)) {
    return {
      reply: `《${contextBook.title}》${contextBook.currentChapterTitle}承接前文线索：主要人物围绕核心秘密与各自立场展开试探，关键伏笔已经显露，后续章节将逐步揭示背后的关联。`,
      action: contextBook.hasMultiVoice
        ? { label: '查看角色与声线', tool: { view: 'cast', bookId: contextBook.id, focus: 'voices' } }
        : { label: '为本书配音', tool: { view: 'cast', bookId: contextBook.id } },
    };
  }

  if (contextBook && /出场人物|人物关系|梳理人物/.test(text)) {
    const roles = contextBook.cast.filter((c) => c.roleType !== 'narrator');
    const summary = roles.length
      ? roles.map((r) => `${r.name}（${r.aliases ?? r.roleLabel}）`).join('、')
      : '当前章节主要围绕核心主角与新登场的关键角色展开对手戏';
    return {
      reply: `《${contextBook.title}》当前已识别的关键人物：${summary}。人物性格与对话线索已记录在书籍档案中。`,
      action: { label: '查看角色档案与声线', tool: { view: 'cast', bookId: contextBook.id, focus: 'voices' } },
    };
  }

  if (contextBook && /解释.*情节|解释.*内容|前文设定/.test(text)) {
    return {
      reply: `这段内容位于《${contextBook.title}》${contextBook.currentChapterTitle}：通过克制的对话与环境氛围推进人物关系，既点出了主角当前的隐秘考量，也为下一章的冲突做好了铺垫。`,
    };
  }

  const quotedTitle = text.match(/[《「]([^》」]+)[》」]/)?.[1]?.trim();
  if (/推荐|找类似/.test(text)) {
    const topic = quotedTitle ?? text.match(/悬疑|末世|科幻|同人/)?.[0] ?? '';
    return { reply: '我整理了几本可以看看。', action: { label: '查看书目', tool: { view: 'book-search', mode: 'ai', query: topic } } };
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
    return {
      reply: `可以为《${book.title}》选章节和角色声线，试听后再确认。`,
      action: { label: '打开配音', tool: { view: 'cast', bookId: book.id } },
    };
  }

  return { reply: /你好|哈喽|嗨/.test(text)
    ? '你好。想找本书，还是聊聊怎么听这本？'
    : '可以告诉我你想找的书，或想调整哪本书的配音和声线。' };
}
