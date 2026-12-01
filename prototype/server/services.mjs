import { createCredentialStore, isOpenRouterKey } from './credentials.mjs';

const openRouter = 'https://openrouter.ai/api/v1';

class ServiceError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

async function readBody(request) {
  if (!request.headers['content-type']?.startsWith('application/json')) {
    throw new ServiceError(415, '需要 JSON 请求');
  }
  const chunks = [];
  let length = 0;
  for await (const chunk of request) {
    length += chunk.length;
    if (length > 200_000) throw new ServiceError(413, '请求内容过长');
    chunks.push(chunk);
  }
  try {
    return JSON.parse(Buffer.concat(chunks).toString('utf8'));
  } catch {
    throw new ServiceError(400, '无法解析请求');
  }
}

async function routerRequest(key, path, body, signal) {
  if (!key) throw new ServiceError(503, '请先在 AI 设置中添加 OpenRouter API 密钥');
  let response;
  try {
    response = await fetch(openRouter + path, {
      method: 'POST',
      headers: { Authorization: 'Bearer ' + key, 'Content-Type': 'application/json' },
      redirect: 'error',
      signal,
      body: JSON.stringify(body),
    });
  } catch {
    throw new ServiceError(502, 'OpenRouter 连接超时或暂时不可用');
  }
  if (response.ok) return response;
  const payload = await response.json().catch(() => null);
  const detail = payload?.error?.message;
  const message = typeof detail === 'string'
    ? detail.replace(/sk-[\w-]+/g, '[已隐藏]').slice(0, 250)
    : '请求失败';
  throw new ServiceError(response.status, 'OpenRouter ' + response.status + ' · ' + message);
}

async function generateSpeech(key, body, signal) {
  if (typeof body?.input !== 'string' || !body.input.trim() || body.input.length > 1200 ||
      typeof body.voice !== 'string' || !/^[A-Za-z]{3,24}$/.test(body.voice)) {
    throw new ServiceError(400, '无效的语音或朗读文本');
  }
  const response = await routerRequest(key, '/audio/speech', {
    model: 'google/gemini-3.8-flash-tts',
    input: body.input,
    voice: body.voice,
    response_format: 'pcm',
    provider: { only: ['google-ai-studio'], allow_fallbacks: false },
  }, signal);
  const contentType = response.headers.get('content-type') ?? '';
  const pcm = Buffer.from(await response.arrayBuffer());
  if (!contentType.startsWith('audio/pcm') || !pcm.length || pcm.length % 2 ||
      /rate=(?!24000(?:\D|$))|channels=(?!1(?:\D|$))/.test(contentType)) {
    throw new ServiceError(502, '语音服务返回了无法播放的音频');
  }
  return pcm;
}

async function generateChat(key, body, signal) {
  if (typeof body?.system !== 'string' || body.system.length > 4500 ||
      typeof body.input !== 'string' || !body.input.trim() || body.input.length > 45000) {
    throw new ServiceError(400, '无效的助手请求');
  }
  const response = await routerRequest(key, '/chat/completions', {
    model: 'openai/gpt-4.1-mini',
    messages: [{ role: 'system', content: body.system }, { role: 'user', content: body.input }],
    max_tokens: body.json ? 2400 : 1400,
    ...(body.json ? { response_format: { type: 'json_object' } } : {}),
    provider: { only: ['openai'], allow_fallbacks: false },
  }, signal);
  const data = await response.json();
  const content = data.choices?.[0]?.message?.content;
  if (typeof content !== 'string' || !content.trim()) {
    throw new ServiceError(502, '助手没有返回内容');
  }
  return { content };
}

async function findBooks(query, signal) {
  const url = new URL('https://openlibrary.org/search.json');
  url.searchParams.set('q', query + ' id_project_gutenberg:*');
  url.searchParams.set('fields', 'title,author_name,id_project_gutenberg');
  url.searchParams.set('limit', '20');
  const response = await fetch(url, { signal, redirect: 'error' });
  if (!response.ok) throw new ServiceError(502, 'Open Library 书目暂时不可用');
  const { docs } = await response.json();
  const found = new Map();
  for (const book of docs) {
    const id = book.id_project_gutenberg?.find((value) => /^\d{1,7}$/.test(value));
    if (id && !found.has(id)) {
      found.set(id, { id, title: book.title, author: book.author_name?.[0] ?? '' });
    }
  }
  return [...found.values()];
}

async function fetchBook(id, signal) {
  const digits = id.slice(0, -1).split('').join('/') || '0';
  const urls = [
    'https://mirrors.xmission.com/gutenberg/' + digits + '/' + id + '/' + id + '-0.txt',
    'https://gutenberg.pglaf.org/cache/epub/' + id + '/pg' + id + '.txt',
  ];
  for (const url of urls) {
    try {
      const response = await fetch(url, { signal, redirect: 'error' });
      if (response.ok && response.headers.get('content-type')?.startsWith('text/plain')) {
        return await response.text();
      }
      await response.body?.cancel();
    } catch {
      if (signal.aborted) break;
    }
  }
  throw new ServiceError(502, '古腾堡计划暂时无法提供这本书的 TXT 正文');
}

export function readerServices(environmentKey) {
  const credentials = createCredentialStore(environmentKey);
  const sendSpeech = (response, pcm) => {
    response.writeHead(200, { 'Content-Type': 'audio/pcm' }).end(pcm);
  };
  const middleware = async (request, response, next) => {
    const url = new URL(request.url, 'http://localhost');
    if (!url.pathname.startsWith('/api/reader/')) return next();
    response.setHeader('Cache-Control', 'no-store');
    const origin = request.headers.origin;
    const expectedOrigin = 'http://' + request.headers.host;
    if ((origin && origin !== expectedOrigin && origin !== 'https://' + request.headers.host) ||
        request.headers['sec-fetch-site'] === 'cross-site') {
      response.writeHead(403).end();
      return;
    }
    const controller = new AbortController();
    const abort = () => controller.abort();
    response.once('close', abort);
    const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(90_000)]);
    try {
      const route = url.pathname.slice('/api/reader/'.length);
      let data;
      if (route === 'settings' && ['GET', 'PUT', 'DELETE'].includes(request.method)) {
        if (request.method === 'PUT') {
          const body = await readBody(request);
          const key = typeof body?.key === 'string' ? body.key.trim() : '';
          if (!isOpenRouterKey(key)) throw new ServiceError(400, '请输入以 sk-or-v1- 开头的 OpenRouter API 密钥');
          await credentials.update(key);
        } else if (request.method === 'DELETE') {
          await credentials.update();
        }
        const { source } = await credentials.read();
        data = { source };
      } else if (request.method === 'POST' && route === 'settings/test') {
        const body = await readBody(request);
        const candidate = typeof body?.key === 'string' ? body.key.trim() : '';
        if (candidate && !isOpenRouterKey(candidate)) throw new ServiceError(400, '请输入有效的 OpenRouter API 密钥');
        const key = candidate || (await credentials.read()).key;
        if (body?.service === 'speech') {
          sendSpeech(response, await generateSpeech(key, { input: '你好，Gemini 语音连接成功。', voice: 'Kore' }, signal));
          return;
        }
        if (body?.service !== 'chat') throw new ServiceError(400, '请选择测试项目');
        await generateChat(key, { system: 'Reply with OK.', input: 'Connection test.' }, signal);
        data = { ok: true };
      } else if (request.method === 'POST' && route === 'speech') {
        const { key } = await credentials.read();
        sendSpeech(response, await generateSpeech(key, await readBody(request), signal));
        return;
      } else if (request.method === 'POST' && route === 'chat') {
        const { key } = await credentials.read();
        data = await generateChat(key, await readBody(request), signal);
      } else if (request.method === 'GET' && route === 'search') {
        const query = url.searchParams.get('q')?.trim();
        data = query ? await findBooks(query.slice(0, 160), signal) : [];
      } else if (request.method === 'GET' && route === 'book' && /^\d{1,7}$/.test(url.searchParams.get('id') ?? '')) {
        data = { text: await fetchBook(url.searchParams.get('id'), signal) };
      } else {
        throw new ServiceError(404, '找不到此接口');
      }
      response.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' }).end(JSON.stringify(data));
    } catch (error) {
      if (response.destroyed) return;
      const status = error instanceof ServiceError ? error.status : 502;
      const message = error instanceof ServiceError ? error.message : '上游服务暂时不可用，请重试';
      response.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' }).end(JSON.stringify({ message }));
    } finally {
      response.off('close', abort);
    }
  };
  const install = (server) => { server.middlewares.use(middleware); };
  return { name: 'reader-services', configureServer: install, configurePreviewServer: install };
}
