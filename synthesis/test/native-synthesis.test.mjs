import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { runInNewContext } from 'node:vm';
import voiceCatalog from '../../src/main/assets/voiceCatalog.json' with { type: 'json' };

const bundle = await readFile(new URL('../../build/synthesis/synthesis.js', import.meta.url), 'utf8');

async function runJob(chapter, cache, { limit = false, speechModel = 'google/gemini-3.8-flash-tts', cast = [] } = {}) {
  const events = [], speech = [], uploads = new Map();
  let wait = 0;
  const DateWithTimers = class extends Date { static now() { return Date.now() + wait; } };
  const globals = { console: { log() {} }, Date: DateWithTimers };
  const execute = (source) => runInNewContext(source, globals);
  execute(bundle);
  const job = { book: { id: 'book', cast, title: '书' }, chapter, changes: [],
    library: { imported: [], globalBindings: [] }, rate: {} };
  execute(`LegadoSynthesis.run(${JSON.stringify(job)})`);
  const reply = (id, data) => execute(`LegadoSynthesis.reply(${JSON.stringify({ id, data })})`);
  const replyBytes = (id, bytes) => execute(`LegadoSynthesis.replyBytes(${id}, new Uint8Array(${JSON.stringify([...bytes])}).buffer)`);
  for (let slices = 0; slices < 250; slices++) {
    await new Promise(setImmediate);
    let request;
    while ((request = JSON.parse(execute('LegadoSynthesis.takeCommands()')))) {
      const { id, route, body } = request;
      if (route === 'timer') {
        wait += body.delay;
        execute(`LegadoSynthesis.fireTimer(${body.id})`);
      } else if (route === 'settings/GET') {
        reply(id, { chatModel: 'test/chat', speechModel });
      } else if (route === 'cache/hash') {
        reply(id, Buffer.from(body.text).toString('hex'));
      } else if (route === 'cache/read') {
        const data = cache.get(body.key);
        if (Buffer.isBuffer(data)) replyBytes(id, data); else reply(id, data ?? null);
      } else if (route === 'cache/write') {
        cache.set(body.key, body.value);
        reply(id, null);
      } else if (route === 'speech/POST') {
        speech.push(body);
        if (limit && speech.length > 1) {
          execute(`LegadoSynthesis.reply({id:${id},message:'限流',code:'openrouter-http-429',retryAfter:'60'})`);
        } else replyBytes(id, new Uint8Array(48));
      } else if (route === 'cache/pcm') {
        const data = Buffer.concat([uploads.get(body.uploadId) ?? Buffer.alloc(0), Buffer.from(body.bytes, 'base64')]);
        if (body.last) cache.set(body.key, data); else uploads.set(body.uploadId, data);
        reply(id, null);
      } else if (route === 'cache/wave') {
        assert.ok(body.pcmKeys.every((key) => cache.has(key)));
        cache.set(body.key, body.pcmKeys);
        reply(id, null);
      } else if (route.startsWith('job/')) {
        events.push({ route, body });
        if (['job/failure', 'job/result', 'job/yield'].includes(route)) return { route, events, speech };
        reply(id, null);
      } else assert.fail(`Unexpected worker route ${route}`);
    }
  }
  assert.fail('Worker did not finish');
}

test('the packaged synthesis worker persists PCM and reuses the completed segment on retry', async () => {
  const chapter = { index: 1, title: '章节', paragraphs: ['一段旁白。', '另一段旁白。'] };
  const cache = new Map();
  const first = await runJob(chapter, cache, { limit: true });
  assert.equal(first.route, 'job/yield', JSON.stringify(first.events.at(-1)));
  const partial = first.events.filter(({ route }) => route === 'job/partial').at(-1).body;
  assert.equal(partial.segments.length, 1);
  const resumed = await runJob({ ...chapter, partialAudio: partial }, cache);
  assert.equal(resumed.route, 'job/result', JSON.stringify(resumed.events.at(-1)));
  assert.equal(resumed.events.at(-1).body.partialAudio.segments.length, 2);
  assert.deepEqual(resumed.speech.map(({ input }) => input), ['另一段旁白。']);
});

test('new narrators use the configured voice for each speech provider', async () => {
  const furina = voiceCatalog['fish-audio'].find(({ name }) => name === '芙宁娜');
  const chapter = { index: 1, title: '章节', paragraphs: ['一段旁白。'] };
  const providers = [
    ['fish-audio/s3-pro:free', furina.id, furina.remoteId],
    ['google/gemini-3.8-flash-tts', 'Leda', 'Leda'],
  ];
  for (const [speechModel, voiceId, requested] of providers) {
    const result = await runJob(chapter, new Map(), { speechModel });
    assert.equal(result.route, 'job/result', JSON.stringify(result.events.at(-1)));
    assert.equal(result.events.find(({ route }) => route === 'job/cast').body.changes[0].role.voiceId, voiceId);
    assert.equal(result.speech[0].voice, requested);
  }

  const saved = { id: 'narrator', name: '旁白', roleType: 'narrator', alternatives: [] };
  const existing = await runJob(chapter, new Map(), { cast: [{ ...saved, voiceId: 'Aoede', voiceProvider: 'google' }] });
  assert.equal(existing.speech[0].voice, 'Aoede');
});
