import assert from 'node:assert/strict';
import test from 'node:test';
import { createServer } from 'vite';

test('greetings use plain chat and conversational replies require no operation array', async (t) => {
  const vite = await createServer({
    configFile: false,
    optimizeDeps: { noDiscovery: true },
    server: { middlewareMode: true, ws: false, watch: null },
    appType: 'custom',
  });
  t.after(() => vite.close());
  const { isGreeting, answerGreeting } = await vite.ssrLoadModule('/src/data/agentModel.ts');
  const { planAgentOperations } = await vite.ssrLoadModule('/src/data/agentOperations.ts');

  const requests = [];
  let content = '你好！今天想读点什么？';
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    assert.equal(url, '/api/reader/chat');
    requests.push(JSON.parse(options.body));
    return Response.json({ content });
  });

  assert.equal(isGreeting('你好'), true);
  assert.equal(isGreeting('你好！'), true);
  assert.equal(isGreeting('你好，帮我打开设置'), false);
  assert.equal(await answerGreeting('你好', new AbortController().signal), content);
  assert.deepEqual({ input: requests[0].input, json: requests[0].json }, { input: '你好', json: false });

  const plan = () => planAgentOperations('你有什么功能？', [], undefined, {}, '');
  for (const reply of [
    '我可以帮你找书。',
    JSON.stringify({ reply: '我可以帮你找书。' }),
    JSON.stringify({ reply: '我可以帮你找书。', operations: null }),
  ]) {
    content = reply;
    assert.deepEqual(await plan(), { reply: '我可以帮你找书。', operations: [], rejected: false });
  }
  content = ['```json', JSON.stringify({ operations: [{ type: 'theme', mode: 'dark' }] }), '```'].join('\n');
  assert.deepEqual((await plan()).operations, [{ type: 'theme', mode: 'dark' }]);
  content = JSON.stringify({ reply: '无效操作', operations: 'delete' });
  await assert.rejects(plan, /操作格式无效/);
});
