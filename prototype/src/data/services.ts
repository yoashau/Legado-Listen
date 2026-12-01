const api = '/api/reader/';

async function request(route: string, options?: RequestInit): Promise<Response> {
  const response = await fetch(api + route, options);
  if (response.ok) return response;
  const error = await response.json().catch(() => null);
  throw new Error(error?.message ?? `服务请求失败（${response.status}）`);
}

async function post(route: string, body: object, signal?: AbortSignal) {
  return request(route, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
    signal,
  });
}

export async function askModel(system: string, input: string, json = false, signal?: AbortSignal): Promise<string> {
  const response = await post('chat', { system, input, json }, signal);
  return (await response.json()).content;
}

export const PCM_BYTES_PER_SECOND = 48_000;

export async function synthesize(input: string, voice: string, signal?: AbortSignal): Promise<ArrayBuffer> {
  const response = await post('speech', { input, voice }, signal);
  return response.arrayBuffer();
}

export function pcmToWave(parts: ArrayBuffer[]): Blob {
  const byteLength = parts.reduce((total, part) => total + part.byteLength, 0);
  const header = new ArrayBuffer(44);
  const view = new DataView(header);
  const label = (offset: number, text: string) => {
    for (let i = 0; i < text.length; i++) view.setUint8(offset + i, text.charCodeAt(i));
  };
  label(0, 'RIFF');
  view.setUint32(4, 36 + byteLength, true);
  label(8, 'WAVEfmt ');
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, 1, true);
  view.setUint32(24, 24_000, true);
  view.setUint32(28, PCM_BYTES_PER_SECOND, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  label(36, 'data');
  view.setUint32(40, byteLength, true);
  return new Blob([header, ...parts], { type: 'audio/wav' });
}

export interface CatalogBook { id: string; title: string; author: string }

export async function searchCatalog(query: string, signal?: AbortSignal): Promise<CatalogBook[]> {
  return (await request('search?q=' + encodeURIComponent(query), { signal })).json();
}

export async function downloadCatalogBook(id: string): Promise<string> {
  return (await (await request('book?id=' + encodeURIComponent(id))).json()).text;
}

export interface AISettings {
  source: 'saved' | 'environment' | 'none';
}

export async function getAISettings(signal?: AbortSignal): Promise<AISettings> {
  return (await request('settings', { signal })).json();
}

export async function saveAIKey(key: string): Promise<AISettings> {
  return (await request('settings', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ key }),
  })).json();
}

export async function removeAIKey(): Promise<AISettings> {
  return (await request('settings', { method: 'DELETE' })).json();
}

export async function testAIService(service: 'chat' | 'speech', key: string, signal?: AbortSignal) {
  const response = await post('settings/test', { service, key: key.trim() || undefined }, signal);
  return service === 'speech' ? pcmToWave([await response.arrayBuffer()]) : null;
}
