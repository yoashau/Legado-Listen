import { request, ServiceError, setTimer } from './host.ts';
import { OpenRouterCooldown, type RunSynthesisRequest } from './synthesisRateLimit.ts';

export const PCM_BYTES_PER_SECOND = 48_000;

export function getAISettings() {
  return request<{ chatModel: string; speechModel: string }>('settings/GET');
}

export async function askModel(system: string, input: string, model: string, run: RunSynthesisRequest) {
  const send = () => request<{ content: string }>('chat/POST', { system, input, json: true, model });
  return (await modelRequest(send, model, false, run)).content;
}

export function synthesize(input: string, voice: string, model: string, run: RunSynthesisRequest) {
  const send = () => request<ArrayBuffer>('speech/POST', { input, voice, model });
  return modelRequest(send, model, true, run);
}

function modelRequest<T>(send: () => Promise<T>, model: string, speech: boolean, run: RunSynthesisRequest) {
  const attempt = async () => {
    try {
      return await send();
    } catch (error) {
      if (error instanceof ServiceError && error.code === 'openrouter-http-429') throw new OpenRouterCooldown(error);
      throw error;
    }
  };
  return retryTransient(() => run(attempt, model, speech));
}

async function retryTransient<T>(send: () => Promise<T>): Promise<T> {
  try {
    return await send();
  } catch (error) {
    if (!(error instanceof ServiceError) ||
        !/^openrouter-(?:timeout|network|http-(?:408|502|503|504|524|529))$/.test(error.code ?? '')) throw error;
    const value = error.retryAfter?.trim();
    const retryAt = value ? (/^\d+$/.test(value) ? Number(value) * 1000 : Date.parse(value) - Date.now()) : 0;
    const delay = Number.isFinite(retryAt) ? Math.max(0, retryAt) : 0;
    if (delay > 30_000) throw error;
    await new Promise<void>((resolve) => setTimer(resolve, Math.max(1500, delay)));
    return send();
  }
}

export function unwrapModelJson(text: string) {
  const trimmed = text.trim();
  return /^```(?:json)?\s*([\s\S]+?)\s*```$/i.exec(trimmed)?.[1].trim() ?? trimmed;
}
