import { useEffect, useRef } from 'react';

import type { UserTheme } from '../api/types';
import { useTheme } from '../theme/ThemeContext';
import { themeFromApi, writeStoredPageSize } from './preferences';
import { useUserPreferences } from './useUserPreferences';

/**
 * Allinea l'interfaccia alle preferenze salvate sul server.
 *
 * Quando la risposta delle preferenze arriva (all'accesso o dopo un cambio) scrive il tema nel
 * `ThemeProvider` — che lo applica a `<html>` e lo copia in `localStorage` — e la dimensione di
 * pagina nella copia locale: così il prossimo avvio parte già con il tema giusto, senza lampo.
 * Il verso opposto (dal tasto del tema al server) lo fanno `useThemePreference`: qui si scrive
 * solo quando il valore del server cambia davvero, per non rimandare indietro lo stesso valore.
 *
 * Non disegna nulla: vive dentro la struttura delle schermate autenticate.
 */
export function PreferencesSync() {
  const query = useUserPreferences();
  const { preference, setPreference } = useTheme();
  const data = query.data;
  const appliedTheme = useRef<UserTheme | null>(null);

  useEffect(() => {
    if (!data) {
      return;
    }
    if (appliedTheme.current === data.theme) {
      return;
    }
    appliedTheme.current = data.theme;
    writeStoredPageSize(data.defaultPageSize);
    const fromServer = themeFromApi(data.theme);
    if (fromServer !== preference) {
      setPreference(fromServer);
    }
  }, [data, preference, setPreference]);

  return null;
}
