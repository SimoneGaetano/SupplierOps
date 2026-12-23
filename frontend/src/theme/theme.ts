/**
 * Tema dell'interfaccia: tre preferenze (chiaro, scuro, sistema) e due temi risolti.
 *
 * La preferenza vive in `localStorage` sotto la chiave `so-theme`; il tema *risolto* è quello che
 * finisce su `<html data-theme="…">` e decide i token in `index.css`. Lo stesso calcolo, in forma
 * minimale, sta nello script inline di `index.html`: serve a dipingere correttamente già il primo
 * fotogramma, prima che questo modulo venga scaricato.
 */

export type ThemePreference = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';

export const THEME_STORAGE_KEY = 'so-theme';
export const THEME_PREFERENCES: ThemePreference[] = ['light', 'dark', 'system'];

const DARK_QUERY = '(prefers-color-scheme: dark)';

export function isThemePreference(value: unknown): value is ThemePreference {
  return value === 'light' || value === 'dark' || value === 'system';
}

/** Preferenza salvata; senza storage disponibile (o valore sconosciuto) vale «sistema». */
export function readStoredPreference(): ThemePreference {
  try {
    const stored = window.localStorage.getItem(THEME_STORAGE_KEY);
    return isThemePreference(stored) ? stored : 'system';
  } catch {
    return 'system';
  }
}

export function writeStoredPreference(preference: ThemePreference): void {
  try {
    window.localStorage.setItem(THEME_STORAGE_KEY, preference);
  } catch {
    // Storage non disponibile: la scelta vale per questa visita, senza errore.
  }
}

/** Il sistema operativo chiede il tema scuro? (senza `matchMedia`, per esempio in un test, no) */
export function systemPrefersDark(): boolean {
  if (typeof window.matchMedia !== 'function') {
    return false;
  }
  try {
    return window.matchMedia(DARK_QUERY).matches === true;
  } catch {
    return false;
  }
}

/** Con «sistema» decide `prefers-color-scheme`; con chiaro/scuro decide l'utente. */
export function resolveTheme(preference: ThemePreference, prefersDark = systemPrefersDark()) {
  if (preference === 'system') {
    return prefersDark ? 'dark' : 'light';
  }
  return preference;
}

/** Scrive il tema risolto su `<html>`: i token CSS e `color-scheme` cambiano subito. */
export function applyTheme(theme: ResolvedTheme): void {
  const root = document.documentElement;
  root.setAttribute('data-theme', theme);
  root.style.colorScheme = theme;
}
