import { defaultNarrator } from './audiobook';
import type { BookItem, CastCharacter, VoiceAlternative } from './mockData';

export function getBookCast(book: BookItem): CastCharacter[] {
  return book.cast.length ? book.cast : [defaultNarrator(book.id)];
}

export function withVoice(character: CastCharacter, voice: VoiceAlternative): CastCharacter {
  return {
    ...character,
    voiceId: voice.id,
    voiceName: voice.name,
    voiceDesc: voice.styleSummary,
    toneHz: voice.toneHz,
    cadence: voice.cadence,
  };
}
