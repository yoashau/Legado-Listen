export type VoiceProvider = 'google' | 'fish-audio';

export interface VoiceAlternative {
  id: string;
  name: string;
  styleSummary: string;
  provider?: VoiceProvider;
  gender?: '男声' | '女声' | '中性';
  remoteId?: string;
  work?: string;
  aliases?: string[];
  genericSafe?: boolean;
}

export interface CastCharacter {
  id: string;
  name: string;
  aliases?: string;
  roleType: 'narrator' | 'ip' | 'original' | 'pending';
  roleLabel: string;
  voiceId: string;
  voiceProvider?: VoiceProvider;
  voiceName: string;
  voiceDesc: string;
  locked: boolean;
  voiceLock?: string;
  alternatives: VoiceAlternative[];
  work?: string;
  localChapter?: number;
  suggestedVoiceId?: string;
  autoCast?: boolean;
}

export interface ChapterItem {
  index: number;
  title: string;
  sourceKey?: string;
  paragraphs?: string[];
  cues?: DialogueCue[];
  audioKey?: string;
  partialAudio?: PartialAudio;
  recastRoles?: string[];
}

export interface PartialAudio {
  planKey: string;
  segments: AudioSegment[];
}

interface DialogueCue {
  startSec: number;
  endSec: number;
  characterId: string;
  voiceName?: string;
  text: string;
}

export interface AudioSegment extends DialogueCue {
  pcmKey: string;
  sourceIndex?: number;
}

export interface BookItem {
  id: string;
  title: string;
  author: string;
  nativeKey?: string;
  nativeSourceKey?: string;
  cast: CastCharacter[];
  mergedSpeakers?: Record<string, string>;
}

export function getChapterParagraphs(chapter: ChapterItem): string[] {
  if (chapter.paragraphs?.length) return chapter.paragraphs;
  return chapter.cues?.map((cue) => cue.text) ?? [];
}
