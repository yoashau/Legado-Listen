import { clearTimer, setTimer, type ServiceError } from './host.ts';

const minute = 60_000;
// OpenRouter's shared free-model cap is 20 RPM. Leave room for other clients and UI actions.
const freeRate = 16;
const minimumRate = 4;
const missedRoundsLimit = 3;
const recoveryWindow = 2 * minute;
const recoveryClips = 8;
const serverBoundaryMargin = 2000;
const providerFallback = 20_000;
const unknownFallback = 65_000;

function secondsOrDate(value: string | undefined, receivedAt: number) {
  const text = value?.trim() ?? '';
  return /^\d+$/.test(text) ? receivedAt + Number(text) * 1000 : Date.parse(text);
}

export class OpenRouterCooldown extends Error {
  readonly receivedAt: number;
  readonly serverRetryAt?: number;
  readonly upstream: boolean;

  constructor(error: ServiceError, receivedAt = Date.now()) {
    super(error.message);
    this.receivedAt = receivedAt;
    const retry = secondsOrDate(error.retryAfter, receivedAt);
    const reset = Number(error.rateLimitReset);
    const deadlines = [retry, reset].filter((time) => Number.isFinite(time) && time >= receivedAt);
    if (deadlines.length) this.serverRetryAt = Math.max(...deadlines) + serverBoundaryMargin;
    this.upstream = error.limitSource === 'upstream_provider_shared_pool';
  }

  get retryAt() {
    return this.serverRetryAt ?? this.receivedAt + (this.upstream ? providerFallback : unknownFallback);
  }
}

export class SynthesisYield extends Error {}

export type RunSynthesisRequest = <T>(send: () => Promise<T>, model: string, speech: boolean) => Promise<T>;

export interface SynthesisRateState {
  until: number;
  rpm: number;
  missedRounds: number;
  paused: boolean;
  stableSince: number;
  successfulClips: number;
  lastStableRpm?: number;
}

export class SynthesisRateLimiter {
  private state: SynthesisRateState;
  private readonly subscribers = new Set<() => void>();
  private readonly waiters = new Set<() => void>();
  private active = 0;
  private epoch = 0;
  private lastStarted = -Infinity;
  private lastFreeStart = -Infinity;

  constructor(saved: Partial<SynthesisRateState>) {
    this.state = { until: 0, rpm: freeRate, missedRounds: 0, paused: false, stableSince: 0, successfulClips: 0, ...saved };
  }

  getSnapshot = () => this.state;

  subscribe = (listener: () => void) => {
    this.subscribers.add(listener);
    return () => { this.subscribers.delete(listener); };
  };

  private wake() {
    for (const resolve of this.waiters) resolve();
  }

  async run<T>(send: () => Promise<T>, model: string, speech: boolean,
    shouldYield: () => boolean,
  ): Promise<T> {
    const free = model.endsWith(':free') || model === 'openrouter/free';
    while (true) {
      const now = Date.now();
      const { paused, until, rpm } = this.state;
      if (paused || until > now || shouldYield()) throw new SynthesisYield();
      const reduced = rpm < freeRate;
      const maxActive = reduced ? 1 : free ? 2 : 3;
      const last = reduced ? this.lastStarted : free ? this.lastFreeStart : -Infinity;
      const delay = last + Math.ceil(minute / rpm) - now;
      if (this.active < maxActive && delay <= 0) {
        this.active++;
        this.lastStarted = now;
        if (free) this.lastFreeStart = now;
        break;
      }
      await this.wait(this.active < maxActive ? delay : undefined);
    }
    const epoch = this.epoch;
    try {
      const result = await send();
      if (speech && epoch === this.epoch) this.recordSpeechSuccess(Date.now());
      return result;
    } catch (error) {
      if (error instanceof OpenRouterCooldown) this.recordLimit(error, epoch);
      throw error;
    } finally {
      this.active--;
      this.wake();
    }
  }

  private recordLimit(error: OpenRouterCooldown, epoch: number) {
    const sameRound = epoch !== this.epoch;
    const missedRounds = this.state.missedRounds + (sameRound ? 0 : 1);
    const fallback = error.upstream
      ? error.receivedAt + Math.min(60_000, providerFallback * 2 ** Math.max(0, missedRounds - 1))
      : error.retryAt;
    const until = Math.max(this.state.until, error.serverRetryAt ?? fallback);
    if (sameRound) {
      if (until > this.state.until) this.update({ until });
      return;
    }
    this.epoch++;
    this.update({
      until, missedRounds, paused: missedRounds >= missedRoundsLimit,
      rpm: this.state.lastStableRpm ?? Math.max(minimumRate, Math.floor(this.state.rpm / 2)),
      stableSince: 0, successfulClips: 0, lastStableRpm: undefined,
    });
  }

  private recordSpeechSuccess(now: number) {
    const { rpm, missedRounds, stableSince, successfulClips } = this.state;
    if (rpm === freeRate && !missedRounds) return;
    const since = stableSince || now;
    const successes = successfulClips + 1;
    if (now - since >= recoveryWindow && successes >= recoveryClips) {
      this.update({ rpm: Math.min(freeRate, rpm + 2), missedRounds: 0, stableSince: now, successfulClips: 0, lastStableRpm: rpm });
    } else {
      this.update({ missedRounds: 0, stableSince: since, successfulClips: successes });
    }
  }

  private update(patch: Partial<SynthesisRateState>) {
    this.state = { ...this.state, ...patch };
    for (const notify of this.subscribers) notify();
    this.wake();
  }

  private wait(delay: number | undefined) {
    return new Promise<void>((resolve) => {
      const ready = () => {
        clearTimer(timer);
        this.waiters.delete(ready);
        resolve();
      };
      const timer = delay === undefined ? undefined : setTimer(ready, delay);
      this.waiters.add(ready);
    });
  }
}
