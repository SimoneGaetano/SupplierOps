import { useEffect, useState } from 'react';

import type { UserPreferencesResponse } from '../../api/types';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { IconInfo, IconMonitor, IconMoon, IconSun } from '../../components/ui/icons';
import { Select } from '../../components/ui/Input';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { cx } from '../../lib/cx';
import {
  PAGE_SIZE_OPTIONS,
  isPageSizeOption,
  readStoredPageSize,
  themeFromApi,
  themeToApi,
  writeStoredPageSize,
  type PageSizeOption,
} from '../../preferences/preferences';
import { useUpdatePreferences, useUserPreferences } from '../../preferences/useUserPreferences';
import { useTheme } from '../../theme/ThemeContext';
import type { ThemePreference } from '../../theme/theme';

const THEME_OPTIONS: { value: ThemePreference; label: string; Icon: typeof IconSun }[] = [
  { value: 'light', label: 'Chiaro', Icon: IconSun },
  { value: 'dark', label: 'Scuro', Icon: IconMoon },
  { value: 'system', label: 'Sistema', Icon: IconMonitor },
];

/** Le tre preferenze del modulo: modifiche locali finché non si preme «Salva modifiche». */
interface PreferencesDraft {
  theme: ThemePreference;
  sidebarCollapsed: boolean;
  defaultPageSize: PageSizeOption;
}

/** I valori del server nella forma del modulo (tema del `ThemeProvider`, misura ammessa). */
function draftFrom(data: UserPreferencesResponse): PreferencesDraft {
  return {
    theme: themeFromApi(data.theme),
    sidebarCollapsed: data.sidebarCollapsed,
    defaultPageSize: isPageSizeOption(data.defaultPageSize)
      ? data.defaultPageSize
      : readStoredPageSize(),
  };
}

/**
 * Aspetto e interfaccia: tre preferenze vere, salvate per utente sul server.
 *
 * - **Tema** a tre vie (chiaro / scuro / sistema), **barra laterale** espansa o compressa e
 *   **righe per pagina** di default (10, 20, 50): si sceglie nel modulo e si salva tutto insieme
 *   con il pulsante **«Salva modifiche»** della sezione, che manda un solo `PATCH`. Finché non si
 *   salva, l'interfaccia resta com'era: il tema si applica al `ThemeProvider` solo dopo che il
 *   server ha accettato il salvataggio (se la `PATCH` fallisce non cambia nulla).
 * - **«Annulla»** riporta i tre controlli ai valori salvati, senza chiamate.
 * - Il tasto del tema in barra in alto resta immediato: quello è un interruttore rapido, non un
 *   modulo da confermare.
 */
export function PreferencesSection() {
  const query = useUserPreferences();
  const { mutateAsync } = useUpdatePreferences();
  const { setPreference } = useTheme();
  const [draft, setDraft] = useState<PreferencesDraft | null>(null);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [saved, setSaved] = useState(false);

  const data = query.data;

  // Il modulo parte dai valori del server una volta sola: un aggiornamento in sottofondo della
  // query non deve cancellare quello che l'utente sta scegliendo.
  useEffect(() => {
    if (data && draft === null) {
      setDraft(draftFrom(data));
    }
  }, [data, draft]);

  if (query.isError) {
    return (
      <section id="aspetto" aria-label="Aspetto e interfaccia" className="scroll-mt-24 space-y-3">
        <h2 className="text-sm font-semibold text-text">Aspetto e interfaccia</h2>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare le preferenze"
          onRetry={() => void query.refetch()}
        />
      </section>
    );
  }
  if (query.isLoading || !data || draft === null) {
    return (
      <section id="aspetto" aria-label="Aspetto e interfaccia" className="scroll-mt-24 space-y-3">
        <h2 className="text-sm font-semibold text-text">Aspetto e interfaccia</h2>
        <DetailSkeleton />
      </section>
    );
  }

  const base = draftFrom(data);
  const dirty =
    draft.theme !== base.theme ||
    draft.sidebarCollapsed !== base.sidebarCollapsed ||
    draft.defaultPageSize !== base.defaultPageSize;

  const update = (patch: Partial<PreferencesDraft>) => {
    setDraft({ ...draft, ...patch });
    setSaved(false);
    setError(null);
  };

  const reset = () => {
    setDraft(base);
    setSaved(false);
    setError(null);
  };

  const submit = async () => {
    setError(null);
    setSaved(false);
    setPending(true);
    try {
      const stored = await mutateAsync({
        theme: themeToApi(draft.theme),
        sidebarCollapsed: draft.sidebarCollapsed,
        defaultPageSize: draft.defaultPageSize,
      });
      setPreference(draft.theme);
      writeStoredPageSize(stored.defaultPageSize);
      setDraft(draftFrom(stored));
      setSaved(true);
    } catch (caught) {
      setError(caught);
    } finally {
      setPending(false);
    }
  };

  return (
    <section id="aspetto" aria-label="Aspetto e interfaccia" className="scroll-mt-24 space-y-3">
      <h2 className="text-sm font-semibold text-text">Aspetto e interfaccia</h2>
      <Card className="space-y-6 p-4 sm:p-5">
        <fieldset>
          <legend className="text-xs font-medium text-text-muted">Tema</legend>
          <div className="mt-2 flex flex-wrap gap-2">
            {THEME_OPTIONS.map(({ value, label, Icon }) => (
              <label
                key={value}
                className={cx(
                  'flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-2 text-sm transition-colors',
                  draft.theme === value
                    ? 'border-primary/50 bg-primary-soft font-semibold text-primary-ink'
                    : 'border-border text-text-muted hover:bg-surface-muted hover:text-text',
                )}
              >
                <input
                  type="radio"
                  name="settings-theme"
                  value={value}
                  checked={draft.theme === value}
                  disabled={pending}
                  onChange={() => update({ theme: value })}
                  className="size-4"
                />
                <Icon className="size-4" />
                {label}
              </label>
            ))}
          </div>
        </fieldset>

        <fieldset>
          <legend className="text-xs font-medium text-text-muted">Barra laterale</legend>
          <div className="mt-2 flex flex-wrap gap-2">
            {[
              { value: false, label: 'Espansa' },
              { value: true, label: 'Compressa' },
            ].map((option) => (
              <label
                key={option.label}
                className={cx(
                  'flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-2 text-sm transition-colors',
                  draft.sidebarCollapsed === option.value
                    ? 'border-primary/50 bg-primary-soft font-semibold text-primary-ink'
                    : 'border-border text-text-muted hover:bg-surface-muted hover:text-text',
                )}
              >
                <input
                  type="radio"
                  name="settings-sidebar"
                  checked={draft.sidebarCollapsed === option.value}
                  disabled={pending}
                  onChange={() => update({ sidebarCollapsed: option.value })}
                  className="size-4"
                />
                {option.label}
              </label>
            ))}
          </div>
        </fieldset>

        <div className="max-w-xs">
          <label htmlFor="settings-page-size" className="block text-xs font-medium text-text-muted">
            Righe per pagina di default
          </label>
          <Select
            id="settings-page-size"
            className="mt-1.5"
            value={String(draft.defaultPageSize)}
            disabled={pending}
            onChange={(event) => {
              const next = Number(event.target.value);
              if (isPageSizeOption(next)) {
                update({ defaultPageSize: next });
              }
            }}
          >
            {PAGE_SIZE_OPTIONS.map((option) => (
              <option key={option} value={option}>
                {option} righe
              </option>
            ))}
          </Select>
          <p className="mt-1.5 text-xs text-text-muted">
            È la dimensione iniziale degli elenchi: fornitori, prodotti, richieste, ordini,
            incidenti, KPI e utenti.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="primary" onClick={() => void submit()} disabled={!dirty || pending}>
            {pending ? 'Salvataggio in corso…' : 'Salva modifiche'}
          </Button>
          {dirty && !pending && (
            <Button variant="secondary" onClick={reset}>
              Annulla
            </Button>
          )}
        </div>
        <p className="text-xs text-text-muted">
          Le modifiche hanno effetto dopo «Salva modifiche»: tema, barra laterale e righe per pagina
          partono insieme.
        </p>

        {saved && (
          <Alert tone="success" icon={<IconInfo className="size-5" />} title="Preferenze salvate">
            <p>Tema, barra laterale e righe per pagina sono già attivi.</p>
          </Alert>
        )}
        {error !== null && <ProblemAlert error={error} title="Preferenze non salvate" />}
      </Card>
    </section>
  );
}
