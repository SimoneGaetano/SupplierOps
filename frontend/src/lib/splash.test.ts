import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { SPLASH_ELEMENT_ID, hideSplash } from './splash';

function addSplash(): HTMLElement {
  const splash = document.createElement('div');
  splash.id = SPLASH_ELEMENT_ID;
  document.body.appendChild(splash);
  return splash;
}

describe('splash di avvio', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
    document.body.innerHTML = '';
    delete window.__soSplashStartedAt;
  });

  it('non toglie la splash prima della durata minima di 500 ms', () => {
    window.__soSplashStartedAt = Date.now();
    addSplash();

    hideSplash();

    vi.advanceTimersByTime(400);
    expect(document.getElementById(SPLASH_ELEMENT_ID)).not.toBeNull();

    vi.advanceTimersByTime(150);
    expect(document.getElementById(SPLASH_ELEMENT_ID)?.classList.contains('so-splash-out')).toBe(
      true,
    );

    vi.advanceTimersByTime(300);
    expect(document.getElementById(SPLASH_ELEMENT_ID)).toBeNull();
  });

  it('toglie subito la splash se il caricamento è già durato più di 500 ms', () => {
    window.__soSplashStartedAt = Date.now() - 2000;
    addSplash();

    hideSplash();
    vi.advanceTimersByTime(1);

    expect(document.getElementById(SPLASH_ELEMENT_ID)?.classList.contains('so-splash-out')).toBe(
      true,
    );
    vi.advanceTimersByTime(300);
    expect(document.getElementById(SPLASH_ELEMENT_ID)).toBeNull();
  });

  it('non fa nulla se la splash non esiste (pagina già avviata)', () => {
    window.__soSplashStartedAt = Date.now();
    expect(() => hideSplash()).not.toThrow();
    expect(document.getElementById(SPLASH_ELEMENT_ID)).toBeNull();
  });
});
