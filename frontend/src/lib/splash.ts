/**
 * Splash di avvio (il div `#so-splash` scritto a mano in `index.html`).
 *
 * La splash si vede prima che il bundle React venga eseguito: quando React ha montato, questa
 * funzione la toglie, ma non prima di `SPLASH_MIN_MS` dall'inizio del caricamento (una splash che
 * sparisce in 30 ms si legge come un lampo). La durata si misura da `window.__soSplashStartedAt`,
 * che lo script inline di `index.html` scrive appena parte la pagina.
 */

export const SPLASH_MIN_MS = 500;
const SPLASH_FADE_MS = 250;
export const SPLASH_ELEMENT_ID = 'so-splash';

declare global {
  interface Window {
    __soSplashStartedAt?: number;
  }
}

export function hideSplash(): void {
  const splash = document.getElementById(SPLASH_ELEMENT_ID);
  if (!splash || splash.dataset.hiding === 'true') {
    return;
  }
  splash.dataset.hiding = 'true';

  const startedAt = window.__soSplashStartedAt ?? Date.now();
  const elapsed = Date.now() - startedAt;
  const remaining = Math.max(0, SPLASH_MIN_MS - elapsed);

  window.setTimeout(() => {
    splash.classList.add('so-splash-out');
    window.setTimeout(() => splash.remove(), SPLASH_FADE_MS);
  }, remaining);
}
