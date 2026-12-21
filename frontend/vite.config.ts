import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

/**
 * Configurazione di Vite per la SPA di SupplierOps.
 *
 * In sviluppo la pagina gira su http://localhost:5173 e il server Vite inoltra le chiamate HTTP
 * verso l'applicazione Spring su http://localhost:8080: è lo stesso meccanismo con cui in
 * produzione l'applicazione serve la pagina dalla propria origine (nessun CORS da nessuna parte).
 */
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://localhost:8080' },
      '/actuator': { target: 'http://localhost:8080' },
      '/v3/api-docs': { target: 'http://localhost:8080' },
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    restoreMocks: true,
  },
});
