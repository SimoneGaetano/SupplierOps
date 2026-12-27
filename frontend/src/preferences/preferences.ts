import type { UserTheme } from '../api/types';
import type { ThemePreference } from '../theme/theme';

/**
 * Preferenze dell'utente: chiavi locali, misure ammesse e traduzione del tema.
 *
 * Le preferenze vere stanno sul server (`/api/v1/users/me/preferences`); in `localStorage` ne
 * resta una copia per dipingere subito al primo fotogramma, prima che la risposta arrivi: il tema
 * in `so-theme` (letto anche dallo script inline di `index.html`), la barra laterale in
 * `so-sidebar` (usata da `AppShell`) e le righe per pagina in `so-page-size`.
 */

/** Chiave della dimensione di pagina scelta dall'utente. */
export const PAGE_SIZE_STORAGE_KEY = 'so-page-size';

/** Le tre misure ammesse, le stesse del vincolo sul database. */
export const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;

export type PageSizeOption = (typeof PAGE_SIZE_OPTIONS)[number];

/** Misura usata dagli elenchi quando l'utente non ha ancora scelto: è quella di sempre. */
export const DEFAULT_PAGE_SIZE: PageSizeOption = 10;

export function isPageSizeOption(value: unknown): value is PageSizeOption {
  return PAGE_SIZE_OPTIONS.includes(value as PageSizeOption);
}

/** Righe per pagina salvate in locale; senza una scelta valida vale il default. */
export function readStoredPageSize(): PageSizeOption {
  try {
    const stored = Number(window.localStorage.getItem(PAGE_SIZE_STORAGE_KEY));
    return isPageSizeOption(stored) ? stored : DEFAULT_PAGE_SIZE;
  } catch {
    return DEFAULT_PAGE_SIZE;
  }
}

/** Copia locale della scelta: serve solo al primo render, il valore vero è sul server. */
export function writeStoredPageSize(size: number): void {
  try {
    if (isPageSizeOption(size)) {
      window.localStorage.setItem(PAGE_SIZE_STORAGE_KEY, String(size));
    }
  } catch {
    // Storage non disponibile: la scelta vale per questa visita.
  }
}

/** Il tema dell'API (`LIGHT`, `DARK`, `SYSTEM`) nella forma usata dal `ThemeProvider`. */
export function themeFromApi(theme: UserTheme): ThemePreference {
  return theme.toLowerCase() as ThemePreference;
}

/** Il tema del `ThemeProvider` nella forma attesa dall'API. */
export function themeToApi(preference: ThemePreference): UserTheme {
  return preference.toUpperCase() as UserTheme;
}
