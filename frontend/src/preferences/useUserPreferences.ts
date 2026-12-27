import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { getPreferences, updatePreferences } from '../api/endpoints';
import type { UpdatePreferencesRequest, UserPreferencesResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useTheme } from '../theme/ThemeContext';
import type { ThemePreference } from '../theme/theme';
import { readStoredPageSize, themeToApi, type PageSizeOption } from './preferences';

/** Chiave della query delle preferenze: una sola per sessione, condivisa da schermate e sync. */
export const PREFERENCES_QUERY_KEY = ['preferences'] as const;

/** Preferenze dell'utente autenticato, lette dal server (una richiesta per sessione). */
export function useUserPreferences() {
  const { status } = useAuth();
  return useQuery({
    queryKey: PREFERENCES_QUERY_KEY,
    queryFn: getPreferences,
    enabled: status === 'authenticated',
    staleTime: 5 * 60 * 1000,
  });
}

/**
 * Salvataggio parziale delle preferenze: la risposta del server (l'oggetto completo) diventa il
 * nuovo valore in cache, così chi legge `useUserPreferences` vede subito il dato salvato.
 */
export function useUpdatePreferences() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (patch: UpdatePreferencesRequest) => updatePreferences(patch),
    onSuccess: (data: UserPreferencesResponse) => {
      queryClient.setQueryData(PREFERENCES_QUERY_KEY, data);
    },
  });
}

/**
 * Tema con salvataggio: applica la scelta al `ThemeProvider` (effetto immediato) e la manda al
 * server con un `PATCH` parziale. Lo usano il tasto unico della barra in alto e il selettore a
 * tre vie delle impostazioni: un solo punto che scrive la preferenza del tema.
 */
export function useThemePreference() {
  const { preference, setPreference } = useTheme();
  const update = useUpdatePreferences();

  const change = async (next: ThemePreference) => {
    setPreference(next);
    await update.mutateAsync({ theme: themeToApi(next) });
  };

  return { preference, change, pending: update.isPending, error: update.error };
}

/**
 * Righe per pagina di default delle pagine elenco.
 *
 * Legge la copia locale delle preferenze (scritta da `PreferencesSync` quando la risposta del
 * server arriva): è un valore iniziale, disponibile già al primo render, senza aspettare una
 * chiamata. Il selettore in «Account e impostazioni» aggiorna subito la copia.
 */
export function useDefaultPageSize(): PageSizeOption {
  return readStoredPageSize();
}
