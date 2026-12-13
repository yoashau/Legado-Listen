import { fireTimer, reply, replyBytes, request, takeCommands } from './host.ts';
import { generateChapter, recastChapter } from './audiobook.ts';
import { SynthesisRateLimiter, SynthesisYield, OpenRouterCooldown, type RunSynthesisRequest, type SynthesisRateState } from './synthesisRateLimit.ts';
import { mergeWindowCast, type CastingChange } from './rollingCasting.ts';
import { getChapterParagraphs, type BookItem, type ChapterItem } from './models.ts';
import type { VoiceLibrary } from './voiceLibrary.ts';

interface Job {
  book: BookItem;
  chapter: ChapterItem;
  library: VoiceLibrary;
  rate: Partial<SynthesisRateState>;
  changes: CastingChange[];
}

let yielding = false;
function publish(route: string, body: object) {
  void request(route, body).catch(() => {});
}

async function run({ book, chapter, library, rate, changes }: Job) {
  const limiter = new SynthesisRateLimiter(rate);
  const notifyRate = () => publish('job/rate', limiter.getSnapshot());
  limiter.subscribe(notifyRate);
  const shouldYield = () => yielding;
  const send: RunSynthesisRequest = (sendRequest, model, speech) => limiter.run(sendRequest, model, speech, shouldYield);
  let cast = mergeWindowCast(book.cast, changes, book.mergedSpeakers);
  const getBook = () => ({ ...book, cast });
  const recasting = Boolean(chapter.audioKey && chapter.recastRoles?.length);
  const progress = (percent: number) => publish('job/progress', { percent });
  try {
    let result;
    if (recasting) {
      result = await recastChapter(getBook(), chapter, library, progress, shouldYield, send);
    } else {
      const paragraphs = [...getChapterParagraphs(chapter)];
      if (!paragraphs.length && book.nativeKey) {
        paragraphs.push(...await request<string[]>('sources/chapter', {
          key: book.nativeKey, sourceKey: book.nativeSourceKey, title: book.title, author: book.author, index: chapter.index,
          chapterKey: chapter.sourceKey, chapterTitle: chapter.title,
        }));
      }
      result = await generateChapter(getBook(), { ...chapter, paragraphs }, progress,
        (audio) => publish('job/partial', audio), {
          library, getBook, shouldYield, run: send,
          onCast: (changes: CastingChange[]) => {
            cast = mergeWindowCast(cast, changes, book.mergedSpeakers);
            publish('job/cast', { changes });
          },
        });
    }
    publish('job/result', result);
  } catch (error) {
    if (error instanceof SynthesisYield || error instanceof OpenRouterCooldown) publish('job/yield', {});
    else publish('job/failure', { message: error instanceof Error ? error.message : String(error) });
  }
}

Object.assign(globalThis, { LegadoSynthesis: {
  run: (job: Job) => { void run(job); },
  yield: () => { yielding = true; },
  reply, replyBytes, takeCommands, fireTimer,
} });
