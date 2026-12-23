import { createContext, useContext } from 'react';

import type { ResolvedTheme, ThemePreference } from './theme';

export interface ThemeContextValue {
  /** Scelta dell'utente: chiaro, scuro o sistema (segue il sistema operativo). */
  preference: ThemePreference;
  /** Tema effettivamente applicato: quello che sta su `<html data-theme>`. */
  theme: ResolvedTheme;
  setPreference: (preference: ThemePreference) => void;
}

export const ThemeContext = createContext<ThemeContextValue | null>(null);

export function useTheme(): ThemeContextValue {
  const context = useContext(ThemeContext);
  if (!context) {
    throw new Error('useTheme deve essere usato dentro ThemeProvider');
  }
  return context;
}
