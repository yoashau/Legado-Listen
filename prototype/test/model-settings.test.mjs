import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import { readerServices } from '../server/services.mjs';

test('model selection persists and keeps text and speech on their permitted providers', async (t) => {
  const oldConfig = process.env.XDG_CONFIG_HOME;
  const folder = await mkdtemp(join(tmpdir(), 'legado-model-test-'));
  process.env.XDG_CONFIG_HOME = folder;
  const plugin = readerServices();
  if (oldConfig === undefined) delete process.env.XDG_CONFIG_HOME;
  else process.env.XDG_CONFIG_HOME = oldConfig;
  t.after(() => rm(folder, { recursive: true, force: true }));

  let middleware;
  plugin.configureServer({ middlewares: { use(handler) { middleware = handler; } } });
  const server = createServer((request, response) => middleware(request, response, () => response.writeHead(404).end()));
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  t.after(() => new Promise((resolve) => server.close(resolve)));

  const upstream = [];
  const realFetch = globalThis.fetch;
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    if (!String(url).startsWith('https://openrouter.ai/api/v1/')) return realFetch(url, options);
    const body = JSON.parse(options.body);
    upstream.push(body);
    if (String(url).endsWith('/audio/speech')) {
      return new Response(new Uint8Array([0, 0, 1, 0]), { headers: { 'Content-Type': 'audio/pcm;rate=24000;channels=1' } });
    }
    return Response.json({ model: body.model, choices: [{ message: { content: '你好！' } }] });
  });

  const base = 'http://127.0.0.1:' + server.address().port + '/api/reader/';
  const request = (path, method = 'GET', value) => realFetch(base + path, {
    method,
    ...(value && { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(value) }),
  });

  const initial = await (await request('settings')).json();
  assert.equal(initial.source, 'none');
  assert.equal(initial.chatModel, 'openai/gpt-4.1-mini');
  assert.equal(initial.speechModel, 'google/gemini-3.8-flash-tts');
  const testKey = 'sk-or-v1-' + 'a'.repeat(64);
  const saved = await (await request('settings', 'PUT', { key: testKey })).json();
  assert.equal(saved.source, 'saved');
  assert.equal(Object.hasOwn(saved, 'key'), false);

  const models = { chatModel: 'google/gemini-3.8-flash', speechModel: 'openai/example-tts' };
  const bad = await request('settings/models', 'PUT', { ...models, chatModel: 'anthropic/example' });
  assert.equal(bad.status, 400);
  assert.equal((await (await request('settings')).json()).chatModel, initial.chatModel);

  const draft = await request('settings/test', 'POST', { service: 'chat', model: models.chatModel });
  assert.equal((await draft.json()).model, models.chatModel);
  assert.deepEqual(upstream.at(-1).provider, { only: ['google-ai-studio'], allow_fallbacks: false });
  assert.equal((await (await request('settings')).json()).chatModel, initial.chatModel);

  assert.equal((await request('settings/models', 'PUT', models)).status, 200);
  assert.deepEqual(await (await request('settings')).json(), { source: 'saved', ...models });
  const reply = await request('chat', 'POST', { system: 'Reply briefly.', input: '你好' });
  assert.equal((await reply.json()).model, models.chatModel);
  assert.equal(upstream.at(-1).model, models.chatModel);

  const audio = await request('speech', 'POST', { input: '你好', voice: 'Kore' });
  assert.equal(audio.headers.get('content-type'), 'audio/pcm');
  assert.equal(upstream.at(-1).model, models.speechModel);
  assert.equal(upstream.at(-1).voice, 'onyx');
  assert.deepEqual(upstream.at(-1).provider, { only: ['openai'], allow_fallbacks: false });

  const reset = await (await request('settings/models', 'DELETE')).json();
  assert.deepEqual(reset, { ...initial, source: 'saved' });
});
