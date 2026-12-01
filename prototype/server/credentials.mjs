import { randomUUID } from 'node:crypto';
import { mkdir, readFile, rename, rm, writeFile } from 'node:fs/promises';
import { homedir } from 'node:os';
import { join } from 'node:path';
import defaults from '../src/data/modelDefaults.json' with { type: 'json' };

export const isOpenRouterKey = (key) => typeof key === 'string' && /^sk-or-v1-[A-Za-z0-9_-]{24,180}$/.test(key);

export function modelProvider(model) {
  if (typeof model !== 'string' || model.length > 150) return undefined;
  if (/^openai\/[a-z0-9][a-z0-9._-]*(?::[a-z0-9-]+)?$/.test(model)) return 'openai';
  if (/^google\/gemini-[a-z0-9][a-z0-9._-]*(?::[a-z0-9-]+)?$/.test(model)) return 'google-ai-studio';
}

export function createCredentialStore(environmentKey) {
  const folder = join(process.env.XDG_CONFIG_HOME || join(homedir(), '.config'), 'legado-reader');
  const keyPath = join(folder, 'openrouter.key');
  const modelPath = join(folder, 'models.json');
  let writes = Promise.resolve();

  async function readOptional(path) {
    try {
      return await readFile(path, 'utf8');
    } catch (error) {
      if (error.code !== 'ENOENT') throw error;
    }
  }

  async function read() {
    const [rawKey, rawModels] = await Promise.all([readOptional(keyPath), readOptional(modelPath)]);
    const savedKey = rawKey?.trim();
    let models = defaults;
    if (rawModels) {
      try {
        const saved = JSON.parse(rawModels);
        models = {
          chatModel: modelProvider(saved?.chatModel) ? saved.chatModel : defaults.chatModel,
          speechModel: modelProvider(saved?.speechModel) ? saved.speechModel : defaults.speechModel,
        };
      } catch { /* Keep defaults if the local preferences file is unreadable JSON. */ }
    }
    return {
      key: savedKey || environmentKey,
      source: savedKey ? 'saved' : environmentKey ? 'environment' : 'none',
      ...models,
    };
  }

  function updateFile(path, content) {
    const operation = writes.then(async () => {
      if (content === undefined) {
        await rm(path, { force: true });
        return;
      }
      await mkdir(folder, { recursive: true, mode: 0o700 });
      const temporary = path + '.tmp-' + randomUUID();
      try {
        await writeFile(temporary, content + '\n', { flag: 'wx', mode: 0o600 });
        await rename(temporary, path);
      } finally {
        await rm(temporary, { force: true });
      }
    });
    writes = operation.catch(() => {});
    return operation;
  }

  return {
    read,
    updateKey: (key) => updateFile(keyPath, key),
    updateModels: (models) => updateFile(modelPath, models === undefined ? undefined : JSON.stringify(models)),
  };
}
