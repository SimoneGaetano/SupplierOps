import { useQuery } from '@tanstack/react-query';
import { useId, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';

import { searchGlobal } from '../../api/endpoints';
import type { SearchSectionKey } from '../../api/types';
import { cx } from '../../lib/cx';
import { useDebouncedValue } from '../../lib/useDebouncedValue';
import { IconSearch } from '../ui/icons';
import { Input } from '../ui/Input';
import { ProblemAlert } from '../ui/ProblemAlert';
import { SearchResults } from './SearchResults';

/** I chip del pannello: «Tutte» non restringe nulla, gli altri passano un solo `types`. */
const CHIPS: { key: SearchSectionKey | null; label: string }[] = [
  { key: null, label: 'Tutte' },
  { key: 'suppliers', label: 'Fornitori' },
  { key: 'products', label: 'Prodotti' },
  { key: 'rfqs', label: 'RFQ' },
  { key: 'orders', label: 'Ordini' },
  { key: 'incidents', label: 'Incidenti' },
];

interface SearchPanelProps {
  /** Testo iniziale (la pagina `/search?q=…`). */
  initialQuery?: string;
  /** Attesa dopo l'ultimo tasto; nei test si accorcia, in pagina sono 300 ms. */
  debounceMs?: number;
  autoFocus?: boolean;
  /** Chiamata quando si sceglie un risultato o si apre la pagina dei risultati. */
  onNavigate?: () => void;
  /** Mostra il collegamento «Apri la pagina dei risultati» (nell'overlay sì, nella pagina no). */
  showFullSearchLink?: boolean;
}

/**
 * Ricerca globale «mentre scrivi»: campo, chip di sezione e risultati.
 *
 * Chiama `GET /api/v1/search` con un'attesa dopo l'ultimo tasto e mai prima di due caratteri (il
 * minimo che l'API accetta). Il chip attivo passa `types` all'API, che risponde comunque con tutte
 * e cinque le sezioni (quelle non richieste vuote). Un errore dell'API resta dentro il pannello e
 * non rompe la pagina. Lo stesso componente serve l'overlay (Ctrl/⌘K) e la pagina `/search`.
 */
export function SearchPanel({
  initialQuery = '',
  debounceMs = 300,
  autoFocus = false,
  onNavigate,
  showFullSearchLink = false,
}: SearchPanelProps) {
  const inputId = useId();
  const [term, setTerm] = useState(initialQuery);
  const [activeType, setActiveType] = useState<SearchSectionKey | null>(null);
  const navigate = useNavigate();
  const trimmed = term.trim();
  const debounced = useDebouncedValue(trimmed, debounceMs);
  const enabled = debounced.length >= 2;

  const query = useQuery({
    queryKey: ['global-search', debounced, activeType],
    queryFn: () => searchGlobal(debounced, activeType ? [activeType] : undefined),
    enabled,
    retry: false,
    staleTime: 0,
  });

  const waitingDebounce = debounced !== trimmed;

  const openFullSearch = () => {
    if (trimmed.length >= 2) {
      onNavigate?.();
      navigate(`/search?q=${encodeURIComponent(trimmed)}`);
    }
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    openFullSearch();
  };

  return (
    <form role="search" onSubmit={onSubmit} className="flex flex-col gap-4">
      <div className="relative">
        <IconSearch className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-text-muted" />
        <label htmlFor={inputId} className="sr-only">
          Ricerca globale
        </label>
        <Input
          id={inputId}
          type="search"
          value={term}
          onChange={(event) => setTerm(event.target.value)}
          placeholder="Cerca fornitori, prodotti, richieste, ordini, incidenti…"
          autoComplete="off"
          autoFocus={autoFocus}
          className="pl-9"
        />
      </div>

      <div className="flex flex-wrap gap-2" role="group" aria-label="Sezione della ricerca">
        {CHIPS.map((chip) => {
          const active = activeType === chip.key;
          return (
            <button
              key={chip.label}
              type="button"
              aria-pressed={active}
              onClick={() => setActiveType(chip.key)}
              className={cx(
                'rounded-full border px-3 py-1 text-xs font-medium transition-colors',
                active
                  ? 'border-transparent bg-primary-soft text-primary-ink'
                  : 'border-border bg-surface text-text-muted hover:bg-surface-muted hover:text-text',
              )}
            >
              {chip.label}
            </button>
          );
        })}
      </div>

      <div>
        {trimmed.length === 0 ? (
          <p className="text-sm text-text-muted">
            Scrivi almeno due caratteri: la ricerca guarda fornitori, prodotti, richieste, ordini e
            incidenti.
          </p>
        ) : trimmed.length < 2 ? (
          <p className="text-sm text-text-muted">Digita almeno 2 caratteri.</p>
        ) : waitingDebounce || debounced.length < 2 || query.isFetching ? (
          <p role="status" className="text-sm text-text-muted">
            Ricerca in corso…
          </p>
        ) : query.isError ? (
          <ProblemAlert
            error={query.error}
            title="Ricerca non disponibile"
            onRetry={() => void query.refetch()}
          />
        ) : query.data ? (
          <>
            <SearchResults data={query.data} onNavigate={onNavigate} />
            {showFullSearchLink && (
              <button
                type="button"
                onClick={openFullSearch}
                className="mt-4 text-sm font-medium text-primary-ink hover:underline"
              >
                Apri la pagina dei risultati
              </button>
            )}
          </>
        ) : null}
      </div>
    </form>
  );
}
