import { encodeBytes, request } from './host.ts';

export async function readStored<T>(key: string): Promise<T | undefined> {
  return (await request<T | null>('cache/read', { key })) ?? undefined;
}

let upload = 0;

export async function writeStored(key: string, value: unknown): Promise<void> {
  if (!(value instanceof ArrayBuffer)) return request('cache/write', { key, value });
  const uploadId = `worker-${Date.now()}-${++upload}`;
  const chunkSize = 96 * 1024;
  for (let offset = 0; offset < value.byteLength; offset += chunkSize) {
    const bytes = value.slice(offset, offset + chunkSize);
    await request('cache/pcm', { key, uploadId, offset, bytes: encodeBytes(bytes), last: offset + bytes.byteLength === value.byteLength });
  }
}

export function hashSynthesisText(text: string): Promise<string> {
  return request('cache/hash', { text });
}

export function writeChapterWave(key: string, pcmKeys: string[]): Promise<void> {
  return request('cache/wave', { key, pcmKeys });
}
