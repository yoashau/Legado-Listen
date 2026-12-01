import { randomUUID } from 'node:crypto';
import { mkdir, readFile, rename, rm, writeFile } from 'node:fs/promises';
import { homedir } from 'node:os';
import { dirname, join } from 'node:path';

export const isOpenRouterKey = (key) => typeof key === 'string' && /^sk-or-v1-[A-Za-z0-9_-]{24,180}$/.test(key);

export function createCredentialStore(environmentKey) {
  const folder = process.env.XDG_CONFIG_HOME || join(homedir(), '.config');
  const path = join(folder, 'legado-reader', 'openrouter.key');
  let writes = Promise.resolve();

  async function read() {
    let key;
    try {
      key = (await readFile(path, 'utf8')).trim();
    } catch (error) {
      if (error.code !== 'ENOENT') throw error;
    }
    if (key) return { key, source: 'saved' };
    if (environmentKey) return { key: environmentKey, source: 'environment' };
    return { source: 'none' };
  }

  function update(key) {
    const operation = writes.then(async () => {
      if (!key) {
        await rm(path, { force: true });
        return;
      }

      await mkdir(dirname(path), { recursive: true, mode: 0o700 });
      const temporary = path + '.tmp-' + randomUUID();
      try {
        await writeFile(temporary, key + '\n', { flag: 'wx', mode: 0o600 });
        await rename(temporary, path);
      } finally {
        await rm(temporary, { force: true });
      }
    });
    writes = operation.catch(() => {});
    return operation;
  }

  return { read, update };
}
