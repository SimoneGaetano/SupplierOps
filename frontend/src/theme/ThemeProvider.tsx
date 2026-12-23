import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';

import { ThemeContext } from './ThemeContext';
import {
  applyTheme,
  readStoredPreference,
  resolveTheme,
  systemPrefersDark,
  writeStoredPreference,
  type ThemePreference,
} from './theme';

/**
 * Tiene la preferenza del tema e la applica a `<html>`.
 *
 * All'avvio legge `so-theme` da `localStorage` (lo script inline di `index.html` ha già impostato
 * `data-theme` per il primo paint): qui si riallinea lo stato React e, con «sistema», si resta in
 * ascolto di `prefers-color-scheme`, così il tema segue il sistema operativo anche mentre l'app è
 * aperta. Cambiare tema è immediato: si scrive l'attributo e la preferenza, senza ricaricare.
 */
export function ThemeProvider({ children }: { children: ReactNode }) {
  const [preference, setPreferenceState] = useState<ThemePreference>(() => readStoredPreference());
  const [systemDark, setSystemDark] = useState(() => systemPrefersDark());

  useEffect(() => {
    if (typeof window.matchMedia !== 'function') {
      return;
    }
    const query = window.matchMedia('(prefers-color-scheme: dark)');
    if (typeof query.addEventListener !== 'function') {
      return;
    }
    const onChange = (event: MediaQueryListEvent) => setSystemDark(event.matches);
    query.addEventListener('change', onChange);
    return () => query.removeEventListener('change', onChange);
  }, []);

  const theme = resolveTheme(preference, systemDark);

  useEffect(() => {
    applyTheme(theme);
  }, [theme]);

  const setPreference = useCallback((next: ThemePreference) => {
    setPreferenceState(next);
    writeStoredPreference(next);
  }, []);

  const value = useMemo(
    () => ({ preference, theme, setPreference }),
    [preference, theme, setPreference],
  );

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}
