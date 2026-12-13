import type { CastCharacter, VoiceAlternative, VoiceProvider } from './models.ts';
import voiceCatalog from '../../src/main/assets/voiceCatalog.json' with { type: 'json' };

export interface GlobalVoiceBinding {
  roleName: string;
  narrator: boolean;
  voice: VoiceAlternative;
}

export interface VoiceLibrary {
  imported: VoiceAlternative[];
  globalBindings: GlobalVoiceBinding[];
}

type CatalogEntry = Omit<VoiceAlternative, 'provider' | 'gender'> & { gender?: string };

function readVoices(provider: VoiceProvider, entries: CatalogEntry[]): VoiceAlternative[] {
  return entries.map(({ gender, ...voice }) => ({
    ...voice, gender: gender as VoiceAlternative['gender'], provider,
  }));
}

const catalogs = {
  'fish-audio': readVoices('fish-audio', voiceCatalog['fish-audio']),
  google: readVoices('google', voiceCatalog.google),
};

export function isFishSpeechModel(model?: string) {
  return Boolean(model?.startsWith('fish-audio/'));
}

function modelVoiceProvider(model?: string) {
  if (isFishSpeechModel(model)) return 'fish-audio';
  if (model?.startsWith('google/')) return 'google';
}

export function builtInVoices(model?: string): VoiceAlternative[] {
  return catalogs[modelVoiceProvider(model) ?? 'google'];
}

export function defaultNarratorVoice(model: string): VoiceAlternative {
  const provider = modelVoiceProvider(model);
  const id = provider ? voiceCatalog.narrators[provider] : 'Charon';
  const voice = builtInVoices(model).find((entry) => entry.id === id);
  if (!voice) throw new Error('当前语音模型没有配置旁白音色');
  return voice;
}

export function voiceCompatible(voice: Pick<VoiceAlternative, 'provider'>, model?: string) {
  const provider = modelVoiceProvider(model);
  if (provider === 'fish-audio') return voice.provider === 'fish-audio';
  if (provider === 'google') return !voice.provider || voice.provider === 'google';
  return true;
}

function withVoice(character: CastCharacter, voice: VoiceAlternative): CastCharacter {
  const sameId = (item: VoiceAlternative) => item.id === voice.id && item.provider === voice.provider;
  const existing = character.alternatives.find(sameId);
  const sameVoice = character.voiceId === voice.id && character.voiceProvider === voice.provider &&
    (voice.provider !== 'fish-audio' || existing?.remoteId === voice.remoteId);
  return {
    ...character,
    ...(!sameVoice && { locked: false, voiceLock: undefined }),
    voiceId: voice.id,
    voiceProvider: voice.provider,
    voiceName: voice.name,
    voiceDesc: voice.styleSummary,
    alternatives: existing === voice ? character.alternatives
      : existing ? character.alternatives.map((item) => sameId(item) ? voice : item)
        : [...character.alternatives, voice],
  };
}

function globalBindingFor(library: VoiceLibrary, role: CastCharacter, model: string) {
  const name = role.name.trim().normalize('NFKC');
  return library.globalBindings.find((binding) => voiceCompatible(binding.voice, model) &&
    binding.narrator === (role.roleType === 'narrator') &&
    (binding.narrator || binding.roleName.trim().normalize('NFKC') === name));
}

export function applyGlobalBindings(cast: CastCharacter[], library: VoiceLibrary, model: string) {
  return cast.map((role) => {
    const binding = globalBindingFor(library, role, model);
    return binding && !role.locked && !role.autoCast ? withVoice(role, binding.voice) : role;
  });
}
