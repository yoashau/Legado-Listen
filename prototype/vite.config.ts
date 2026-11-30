import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
import { readerServices } from './server/services.mjs';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), 'OPENROUTER_');
  return {
    plugins: [react(), readerServices(env.OPENROUTER_API_KEY)],
    server: {
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
    },
  };
});
