import { getChapterParagraphs, type AudioSegment, type BookItem, type CastCharacter, type ChapterItem, type PartialAudio, type VoiceAlternative } from './models.ts';
import voiceCatalog from '../../src/main/assets/voiceCatalog.json' with { type: 'json' };
import { applyGlobalBindings, builtInVoices, defaultNarratorVoice, isFishSpeechModel, voiceCompatible, type VoiceLibrary } from './voiceLibrary.ts';
import { canonicalSpeaker, castingRequest, castingWindows, mergeWindowCast, type CastingChange } from './rollingCasting.ts';
import { askModel, getAISettings, PCM_BYTES_PER_SECOND, synthesize, unwrapModelJson } from './services.ts';
import { OpenRouterCooldown, SynthesisYield, type RunSynthesisRequest } from './synthesisRateLimit.ts';
import { hashSynthesisText, readStored, writeStored, writeChapterWave } from './synthesisStorage.ts';

function effectiveVoice(voice: VoiceAlternative, model: string, library: VoiceLibrary, narrator: boolean) {
  if (voiceCompatible(voice, model)) return voice;
  if (narrator) return defaultNarratorVoice(model);
  const builtIn = builtInVoices(model);
  const pool = isFishSpeechModel(model) ? builtIn.filter((entry) => entry.genericSafe) : builtIn;
  const gender = voice.gender ?? voiceCatalog.google.find((entry) => entry.id === speechVoice(voice))?.gender;
  const matching = gender ? pool.filter((entry) => entry.gender === gender) : [];
  const choices = matching.length ? matching : pool;
  const index = Array.from(voice.id).reduce((sum, char) => sum + char.charCodeAt(0), 0) % choices.length;
  const fallback = choices[index] ?? defaultNarratorVoice(model);
  return library.imported.find((entry) => entry.id === fallback.id && entry.provider === fallback.provider) ?? fallback;
}

function speechVoice(voice: VoiceAlternative): string {
  return voice.provider === 'fish-audio' ? voice.remoteId ?? voice.id : voice.id;
}

function voiceName(voice: VoiceAlternative): string {
  if (voice.provider === 'fish-audio') return voice.work ? `${voice.work} · ${voice.name}` : voice.name || voice.id;
  const entry = voiceCatalog.google.find((item) => item.id === speechVoice(voice));
  const name = voice.provider ? voice.name || voice.id : entry?.name ?? voice.id;
  const gender = voice.provider === 'google' || !voice.provider ? entry?.gender ?? voice.gender : voice.gender;
  return gender ? `${name} · ${gender}` : name;
}

function characterVoice(character: CastCharacter): VoiceAlternative {
  return character.alternatives.find((voice) => voice.id === character.voiceId && voice.provider === character.voiceProvider) ?? {
    id: character.voiceId, provider: character.voiceProvider, name: character.voiceName, styleSummary: character.voiceDesc,
  };
}

function roleSpeechVoice(role: CastCharacter, model: string, library: VoiceLibrary): VoiceAlternative {
  const matches = (voice: VoiceAlternative) => voice.id === role.voiceId && voice.provider === role.voiceProvider;
  const selected = library.imported.find(matches) ?? builtInVoices(model).find(matches) ?? characterVoice(role);
  return effectiveVoice(selected, model, library, role.roleType === 'narrator');
}

function speechIdentity(voice: VoiceAlternative, model: string) {
  return JSON.stringify([model, speechVoice(voice), voice.provider ?? '']);
}

function reconcileVoiceLock(role: CastCharacter, model: string, library: VoiceLibrary): CastCharacter {
  if (!role.locked) return role;
  const voice = roleSpeechVoice(role, model, library);
  const identity = speechIdentity(voice, model);
  if (role.voiceLock === identity) return role;
  return { ...role, locked: false, voiceLock: undefined };
}

function configuredCast(cast: CastCharacter[], model: string, library: VoiceLibrary): CastCharacter[] {
  return applyGlobalBindings(cast.map((role) => reconcileVoiceLock(role, model, library)), library, model);
}

function createRole(id: string, name: string, role: string, voice: VoiceAlternative, narrator = false): CastCharacter {
  return {
    id, name, roleType: narrator ? 'narrator' : 'original', roleLabel: role,
    voiceId: voice.id, voiceProvider: voice.provider, voiceName: voice.name, voiceDesc: voice.styleSummary,
    locked: false,
    alternatives: [voice],
  };
}

function defaultNarrator(bookId: string, model: string, library: VoiceLibrary): CastCharacter {
  const voice = defaultNarratorVoice(model);
  const selected = library.imported.find((entry) => entry.id === voice.id && entry.provider === voice.provider) ?? voice;
  const role = createRole(bookId + '-narrator', '旁白', '全书旁白', selected, true);
  return applyGlobalBindings([role], library, model)[0];
}

const MAX_UTTERANCE = 720;

function speechKind(text: string): 'speech' | 'pause' | 'skip' {
  if (/[\p{L}\p{N}]/u.test(text)) return 'speech';
  const marks = text.replace(/[\s\p{Cf}!?！？"'“”‘’「」『』]/gu, '');
  return /^(?:[…⋯]{1,4}|[.．。]{2,12})$/u.test(marks) ? 'pause' : 'skip';
}

function splitForSpeech(paragraphs: string[]) {
  const parts: { text: string; dialogue: boolean }[] = [];
  const quotation = /“([^”]+)”|「([^」]+)」|『([^』]+)』|"([^"\n]+)"/gu;
  const add = (text: string, dialogue: boolean) => {
    let remaining = text.trim();
    while (remaining.length > MAX_UTTERANCE) {
      const window = remaining.slice(0, MAX_UTTERANCE);
      const boundary = Math.max(...Array.from(window.matchAll(/[。！？；.!?;，,\s]/g), (m) => m.index! + 1), 0);
      let end = boundary > MAX_UTTERANCE / 2 ? boundary : MAX_UTTERANCE;
      if (/[\uD800-\uDBFF]/.test(remaining[end - 1])) end--;
      parts.push({ text: remaining.slice(0, end), dialogue });
      remaining = remaining.slice(end).trimStart();
    }
    if (remaining) parts.push({ text: remaining, dialogue });
  };
  for (const paragraph of paragraphs) {
    let offset = 0;
    for (const match of paragraph.matchAll(quotation)) {
      add(paragraph.slice(offset, match.index), false);
      add(match[1] ?? match[2] ?? match[3] ?? match[4], true);
      offset = match.index! + match[0].length;
    }
    add(paragraph.slice(offset), false);
  }
  return parts;
}

function speechLine(text: string, role: CastCharacter, model: string, library: VoiceLibrary) {
  const voice = roleSpeechVoice(role, model, library);
  if (!voiceCompatible(voice, model)) throw new Error(`「${role.name}」的音色不属于当前语音模型，请选择兼容的音色`);
  return {
    text, characterId: role.id, voice: speechVoice(voice),
    voiceName: voiceName(voice),
  };
}

async function cacheId(namespace: string, value: string) {
  return namespace + ':' + await hashSynthesisText(value);
}

const generating = new Map<string, Promise<unknown>>();

function getOrGenerate<T>(id: string, generate: () => Promise<T>): Promise<T> {
  const previous = generating.get(id) ?? Promise.resolve();
  const pending = previous.catch(() => undefined).then(async () => {
    const cached = await readStored<T>(id);
    if (cached !== undefined) return cached;
    const value = await generate();
    await writeStored(id, value);
    return value;
  });
  generating.set(id, pending);
  return pending.finally(() => {
    if (generating.get(id) === pending) generating.delete(id);
  });
}

async function cachedSpeech(text: string, voice: string, model: string, run: RunSynthesisRequest) {
  const id = await cacheId('speech-pcm-v1', JSON.stringify([model, voice, text]));
  const pcm = await getOrGenerate(id, () => synthesize(text, voice, model, run));
  return { pcmKey: id, pcm };
}

async function localPause() {
  const pcmKey = 'speech-pcm-v1:silence-300ms';
  const pcm = await getOrGenerate(pcmKey, async () => new ArrayBuffer(PCM_BYTES_PER_SECOND * 0.3));
  return { pcmKey, pcm };
}

function chapterAudio(planKey: string, onAudio?: (audio: PartialAudio) => void) {
  const segments: AudioSegment[] = [];
  let durationSec = 0;
  return {
    append(clip: { pcm: ArrayBuffer; pcmKey: string }, line: { text: string; characterId: string; voiceName?: string }, sourceIndex: number) {
      const endSec = durationSec + clip.pcm.byteLength / PCM_BYTES_PER_SECOND;
      const { text, characterId, voiceName } = line;
      segments.push({ pcmKey: clip.pcmKey, startSec: durationSec, endSec, text, characterId, voiceName,
        ...(sourceIndex === segments.length ? {} : { sourceIndex }) });
      durationSec = endSec;
      onAudio?.({ planKey, segments: [...segments] });
    },
    async finish() {
      const audioKey = await cacheId('chapter:casting', JSON.stringify([planKey, segments.map(({ pcmKey, characterId }) => [pcmKey, characterId])]));
      await writeChapterWave(audioKey, segments.map(({ pcmKey }) => pcmKey));
      const cues = segments.map(({ startSec, endSec, text, characterId, voiceName }) => ({ startSec, endSec, text, characterId, voiceName }));
      return { audioKey, cues, durationSec, partialAudio: { planKey, segments } };
    },
  };
}

function savedSpeechClips(chapter: ChapterItem) {
  return new Map(chapter.partialAudio?.segments.map((segment, index) => [segment.sourceIndex ?? index, segment]));
}

async function renderClip(text: string, role: CastCharacter, model: string, library: VoiceLibrary,
  run: RunSynthesisRequest, kind: ReturnType<typeof speechKind>,
) {
  if (kind === 'skip') return;
  if (kind === 'pause') return { clip: await localPause(), line: { text, characterId: role.id } };
  const line = speechLine(text, role, model, library);
  const clip = await cachedSpeech(line.text, line.voice, model, run);
  return { clip, line };
}

async function resumeClip(saved: AudioSegment | undefined, index: number, text: string, role: CastCharacter, model: string,
  changed: Set<string>, library: VoiceLibrary, run: RunSynthesisRequest,
) {
  const kind = speechKind(text);
  if (kind === 'speech' && saved?.text === text && saved.characterId === role.id && !changed.has(role.id)) {
    const pcm = await readStored<ArrayBuffer>(saved.pcmKey);
    if (pcm) return { clip: { pcm, pcmKey: saved.pcmKey }, line: saved, index };
  }
  const rendered = await renderClip(text, role, model, library, run, kind);
  if (rendered) return { ...rendered, index };
}

async function appendInOrder(clips: ReturnType<typeof resumeClip>[], audio: ReturnType<typeof chapterAudio>) {
  const pending = clips.map((clip) => clip.then((result) => ({ result }), (error: unknown) => ({ error })));
  for (const task of pending) {
    const outcome = await task;
    if ('error' in outcome) {
      const results = await Promise.all(pending);
      const cooldown = results.flatMap((entry) => 'error' in entry && entry.error instanceof OpenRouterCooldown ? [entry.error] : [])
        .sort((a, b) => b.retryAt - a.retryAt)[0];
      throw cooldown ?? outcome.error;
    }
    const result = outcome.result;
    if (result) audio.append(result.clip, result.line, result.index);
  }
}

function checkSynthesisTurn(shouldYield: () => boolean) {
  if (shouldYield()) throw new SynthesisYield();
}

export async function recastChapter(book: BookItem, chapter: ChapterItem, library: VoiceLibrary,
  onProgress: (percent: number) => void, shouldYield: () => boolean, run: RunSynthesisRequest,
) {
  const previous = chapter.partialAudio;
  if (!previous?.segments.length || !chapter.audioKey) throw new Error('没有可更新的音频片段');
  if (!previous.segments.some(({ text }) => speechKind(text) === 'speech')) throw new Error('这一章没有可配音的正文');
  const { speechModel } = await getAISettings();
  const roles = configuredCast(book.cast, speechModel, library);
  const narrator = roles.find((role) => role.roleType === 'narrator') ?? defaultNarrator(book.id, speechModel, library);
  const affected = new Set(chapter.recastRoles);
  const audio = chapterAudio(previous.planKey);
  for (const [index, segment] of previous.segments.entries()) {
    checkSynthesisTurn(shouldYield);
    const characterId = canonicalSpeaker(segment.characterId, book.mergedSpeakers);
    const role = roles.find((item) => item.id === characterId);
    const changed = affected.has(characterId) || affected.has(segment.characterId);
    const kind = speechKind(segment.text);
    const pcm = !changed && kind === 'speech' ? await readStored<ArrayBuffer>(segment.pcmKey) : undefined;
    const rendered = pcm ? { clip: { pcm, pcmKey: segment.pcmKey }, line: { ...segment, characterId } }
      : await renderClip(segment.text, role ?? narrator, speechModel, library, run, kind);
    if (rendered) audio.append(rendered.clip, rendered.line, segment.sourceIndex ?? index);
    onProgress(5 + Math.floor(90 * (index + 1) / previous.segments.length));
  }
  return audio.finish();
}

interface SynthesisOptions {
  library: VoiceLibrary;
  getBook: () => BookItem;
  onCast: (changes: CastingChange[]) => void;
  shouldYield: () => boolean;
  run: RunSynthesisRequest;
}

export async function generateChapter(book: BookItem, chapter: ChapterItem, onProgress: (percent: number) => void,
  onAudio: (audio: PartialAudio) => void, options: SynthesisOptions,
) {
  const { library, getBook, onCast, shouldYield, run } = options;
  const { chatModel, speechModel } = await getAISettings();
  const paragraphs = getChapterParagraphs(chapter);
  const parts = splitForSpeech(paragraphs);
  if (!parts.some(({ text }) => speechKind(text) === 'speech')) throw new Error('这一章没有可配音的正文');
  const first = parts[0];
  if (!first.dialogue && first.text.length > 220) {
    const sentence = /[。！？.!?]/u.exec(first.text.slice(0, 220));
    if (sentence) {
      const end = sentence.index + 1;
      parts.splice(0, 1, { ...first, text: first.text.slice(0, end) }, { ...first, text: first.text.slice(end).trimStart() });
    }
  }
  const narrator = book.cast.find((role) => role.roleType === 'narrator') ?? defaultNarrator(book.id, speechModel, library);
  const builtIn = builtInVoices(speechModel);
  const fishMode = isFishSpeechModel(speechModel);
  const seen = new Set<string>();
  const voices = [...library.imported, ...builtIn].filter((voice) => {
    const key = `${voice.provider}:${voice.id}`;
    if (!voiceCompatible(voice, speechModel) || seen.has(key)) return false;
    seen.add(key);
    return true;
  });
  const catalog = fishMode ? voices : [];
  const fallback = fishMode ? builtIn.filter((voice) => voice.genericSafe) : voices;
  const key = await cacheId('casting-script-v1', JSON.stringify([book.id, chapter.index, paragraphs]));
  const windows = castingWindows(parts);
  const accumulated: CastingChange[] = [];
  if (!getBook().cast.some((role) => role.roleType === 'narrator')) onCast([{ role: narrator }]);
  const cast = () => {
    const current = getBook();
    const roles = mergeWindowCast(current.cast, accumulated, current.mergedSpeakers);
    const withNarrator = roles.some((role) => role.roleType === 'narrator') ? roles : [narrator, ...roles];
    return configuredCast(withNarrator, speechModel, library);
  };
  const prepare = async (index: number) => {
    const window = windows[index];
    const batch = parts.slice(window.start, window.end);
    if (!batch.some((part) => part.dialogue && speechKind(part.text) === 'speech')) return batch.map(() => '');
    const result = await getOrGenerate(`${key}:${window.start}`, async () => {
      const request = castingRequest({
        title: chapter.title, parts, window, chapter: chapter.index, cast: cast(), catalog, builtIn: fallback,
      });
      const raw = await askModel(request.system, request.input, chatModel, run);
      let nextId = 0;
      return request.resolve(JSON.parse(unwrapModelJson(raw)), (name, desc, voice) => {
        const [role] = applyGlobalBindings(
          [createRole(`${book.id}:speaker:${chapter.index}:${window.start}:${nextId++}`, name, desc, voice)], library, speechModel,
        );
        return { ...role, alternatives: role.voiceProvider ? [characterVoice(role)] : [], autoCast: true };
      });
    });
    accumulated.push(...result.changed);
    if (result.changed.length) onCast(result.changed);
    return result.speakers;
  };

  const audio = chapterAudio(key, onAudio);
  onProgress(5);
  onAudio({ planKey: key, segments: [] });
  let completed = 0;
  const changed = new Set(chapter.recastRoles);
  const saved = savedSpeechClips(chapter);
  const render = async (start: number, speakers: string[]) => {
    for (let offset = 0; offset < speakers.length; offset += 2) {
      checkSynthesisTurn(shouldYield);
      const roles = cast();
      const current = getBook();
      const clips = speakers.slice(offset, offset + 2).map(async (id, i) => {
        const role = roles.find((entry) => entry.id === canonicalSpeaker(id, current.mergedSpeakers)) ??
          roles.find((entry) => entry.roleType === 'narrator') ?? narrator;
        const index = start + offset + i;
        const clip = await resumeClip(saved.get(index), index, parts[index].text, role, speechModel, changed, library, run);
        onProgress(5 + Math.floor(90 * ++completed / parts.length));
        return clip;
      });
      await appendInOrder(clips, audio);
    }
  };

  const begin = (index: number) => prepare(index).then((speakers) => ({ speakers }), (error: unknown) => ({ error }));
  checkSynthesisTurn(shouldYield);
  let pending = begin(0);
  // Narration at the opening can be synthesized while the first dialogue is being assigned.
  if (!parts[0].dialogue) await render(0, ['']);
  for (const [index, window] of windows.entries()) {
    if (index > 0) checkSynthesisTurn(shouldYield);
    const result = await pending;
    checkSynthesisTurn(shouldYield);
    if ('error' in result) throw result.error;
    if (index + 1 < windows.length) pending = begin(index + 1);
    const skip = index === 0 && !parts[0].dialogue ? 1 : 0;
    await render(window.start + skip, result.speakers.slice(skip));
  }
  return audio.finish();
}
