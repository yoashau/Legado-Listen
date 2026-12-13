interface Command {
  id?: number;
  route: string;
  body?: object;
}

interface Reply {
  id: number;
  data?: unknown;
  message?: string;
  code?: string;
  retryAfter?: string;
  rateLimitReset?: string;
  limitSource?: string;
}

export class ServiceError extends Error {
  constructor(reply: Reply) {
    super(reply.message);
    this.code = reply.code;
    this.retryAfter = reply.retryAfter;
    this.rateLimitReset = reply.rateLimitReset;
    this.limitSource = reply.limitSource;
  }

  readonly code?: string;
  readonly retryAfter?: string;
  readonly rateLimitReset?: string;
  readonly limitSource?: string;
}

declare const console: { log(message: string): void };

const commands: Command[] = [];
const requests = new Map<number, (value: Reply) => void>();
let nextRequest = 0;

function enqueue(command: Command) {
  commands.push(command);
  console.log('legado-synthesis');
}

export function takeCommands() {
  return JSON.stringify(commands.shift() ?? null);
}

export function request<T>(route: string, body?: object): Promise<T> {
  const id = ++nextRequest;
  return new Promise((resolve, reject) => {
    requests.set(id, (value) => {
      if (value.message) reject(new ServiceError(value));
      else resolve(value.data as T);
    });
    enqueue({ id, route, body });
  });
}

export function reply(value: Reply) {
  const complete = requests.get(value.id);
  requests.delete(value.id);
  complete?.(value);
}

export function replyBytes(id: number, data: ArrayBuffer) {
  reply({ id, data });
}

const timers = new Map<number, () => void>();
let nextTimer = 0;

export function setTimer(callback: () => void, delay: number) {
  const id = ++nextTimer;
  timers.set(id, callback);
  enqueue({ route: 'timer', body: { id, delay } });
  return id;
}

export function clearTimer(id: number | undefined) {
  if (id !== undefined) timers.delete(id);
}

export function fireTimer(id: number) {
  const callback = timers.get(id);
  timers.delete(id);
  callback?.();
}

export function encodeBytes(value: ArrayBuffer) {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
  const input = new Uint8Array(value);
  const output: string[] = [];
  for (let offset = 0; offset < input.length; offset += 3) {
    const packed = (input[offset] << 16) | ((input[offset + 1] ?? 0) << 8) | (input[offset + 2] ?? 0);
    output.push(alphabet[packed >>> 18], alphabet[(packed >>> 12) & 63],
      offset + 1 < input.length ? alphabet[(packed >>> 6) & 63] : '=', offset + 2 < input.length ? alphabet[packed & 63] : '=');
  }
  return output.join('');
}
