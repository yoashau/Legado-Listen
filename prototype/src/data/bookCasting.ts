import type { BookItem, CastCharacter, VoiceAlternative } from './mockData';

export function getBookCast(book: BookItem): CastCharacter[] {
  if (book.cast.length > 0) return book.cast;
  const isDune = book.id === 'dune';
  const isDeepSpace = book.id === 'deep-space';
  const narId = `${book.id}-narrator`;
  const leadId = `${book.id}-lead`;
  return [
    {
      id: narId,
      name: '旁白',
      roleType: 'narrator',
      roleLabel: '全书叙述',
      voiceId: `${book.id}-v-nar-1`,
      voiceName: '沉稳叙事男声',
      voiceDesc: isDune ? '厚重苍茫、富有史诗沙海质感' : '冷峻克制、富有深空科幻叙事张力',
      locked: false,
      toneHz: 158,
      cadence: [158, 170, 152, 162],
      alternatives: [
        { id: `${book.id}-v-nar-1`, name: '沉稳叙事男声', styleSummary: '厚实沉静、长篇耐听', toneHz: 158, cadence: [158, 170, 152, 162] },
        { id: `${book.id}-v-nar-2`, name: '温润知性女声', styleSummary: '清透克制、层次分明', toneHz: 238, cadence: [238, 252, 230, 244] },
      ],
    },
    {
      id: leadId,
      name: isDune ? '保罗·厄崔迪' : isDeepSpace ? '林弦' : '主角',
      aliases: isDune ? '穆阿迪布' : isDeepSpace ? '深空领航员' : undefined,
      roleType: 'original',
      roleLabel: '主角',
      voiceId: `${book.id}-v-lead-1`,
      voiceName: '清冽青年男声',
      voiceDesc: isDune ? '敏锐克制、隐含少年预知者张力' : '冷静果断、带无线电近场呼吸质感',
      locked: false,
      toneHz: 184,
      cadence: [184, 198, 176, 188],
      alternatives: [
        { id: `${book.id}-v-lead-1`, name: '清冽青年男声', styleSummary: '干净敏锐、青年感鲜明', toneHz: 184, cadence: [184, 198, 176, 188] },
        { id: `${book.id}-v-lead-2`, name: '低沉内敛男声', styleSummary: '更沉稳克制、压低情绪外放', toneHz: 154, cadence: [154, 166, 148, 158] },
      ],
    },
  ];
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
