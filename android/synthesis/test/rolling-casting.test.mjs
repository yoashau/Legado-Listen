import assert from 'node:assert/strict';
import test from 'node:test';
import { canonicalSpeaker, castingRequest, castingWindows, mergeWindowCast } from '../src/rollingCasting.ts';

const general = { id: 'general', name: '通用声线' };
const catalog = [
  { id: 'ayaka', work: '原神', name: '神里绫华', aliases: ['绫华', '凌华'], remoteId: 'a'.repeat(32) },
  { id: 'rosaria', work: '原神', name: '罗莎莉亚', remoteId: 'b'.repeat(32) },
];

const createRole = (name, desc, voice) => ({ id: name, name, roleLabel: desc, voiceId: voice.id, roleType: 'original' });
const assign = (parts, cast = [], chapter = 1) => castingRequest({
  title: '测试章节', window: castingWindows(parts)[0], parts, chapter, cast, catalog, builtIn: [general],
});

test('a later name keeps the previous voice and offers the dedicated voice', () => {
  const unknown = createRole('蓝白裙少女', '来访者', general);
  const parts = [{ text: '少女说道', dialogue: false }, { text: '我是神里绫华。', dialogue: true }];
  const outcome = assign(parts, [unknown]).resolve({
    lines: { 1: '神里绫华' },
    reveals: [{ old: unknown.name, name: '神里绫华', work: '原神', quote: '我是神里绫华。' }],
  }, createRole);
  const [known] = mergeWindowCast([unknown], outcome.changed);
  assert.equal(known.id, unknown.id);
  assert.equal(known.name, '神里绫华');
  assert.equal(known.voiceId, general.id);
  assert.equal(known.suggestedVoiceId, 'ayaka');
  assert.deepEqual(outcome.speakers, ['', unknown.id]);
});

test('a similar catalog name cannot claim an observed character', () => {
  const parts = [{ text: '罗莎琳说', dialogue: false }, { text: '等一等。', dialogue: true }];
  const { changed } = assign(parts).resolve({
    lines: { 1: '罗莎莉亚' },
    newSpeakers: [{ name: '罗莎莉亚', work: '原神', aliases: ['罗莎琳'], voice: general.id }],
  }, createRole);
  assert.equal(changed[0].role.name, '罗莎琳');
  assert.equal(changed[0].role.voiceId, general.id);
});

test('local speakers stay in their chapter and manual merges survive replaying cached windows', () => {
  const old = { ...createRole('队长', '车队队长', general), id: 'first', localChapter: 1 };
  const parts = [{ text: '千岩军队长喊道', dialogue: false }, { text: '站住。', dialogue: true }];
  const { speakers } = assign(parts, [old], 2).resolve({ lines: { 1: '队长' } }, createRole);
  assert.notEqual(speakers[1], old.id);
  const discarded = createRole('面具女人', '未知人物', general);
  const target = { ...createRole('罗莎琳', '女士', general), aliases: discarded.name };
  const merged = { [discarded.id]: target.id };
  assert.equal(canonicalSpeaker(discarded.id, merged), target.id);
  assert.deepEqual(mergeWindowCast([target], [{ role: discarded }], merged), [target]);
});
