import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';

import { ApiError } from '../api/client';
import { searchGlobal } from '../api/endpoints';
import { useDebouncedValue } from '../lib/useDebouncedValue';
import { SearchResults } from './SearchResults';

interface SearchBarProps {
  /** Attesa prima di chiamare l'API; nei test si accorcia, in pagina sono 300 ms. */
  debounceMs?: number;
}

/**
 * Barra di ricerca globale «mentre scrivi», presente nell'intestazione di tutte le schermate.
 *
 * Chiama `GET /api/v1/search` con un'attesa dopo l'ultimo tasto e mai prima di due caratteri
 * (il minimo che l'API accetta). Un errore dell'API resta dentro il riquadro dei risultati e non
 * rompe la pagina. Inviare il modulo apre la pagina dedicata `/search?q=…`.
 */
export function SearchBar({ debounceMs = 300 }: SearchBarProps) {
  const [term, setTerm] = useState('');
  const navigate = useNavigate();
  const trimmed = term.trim();
  const debounced = useDebouncedValue(trimmed, debounceMs);
  const enabled = debounced.length >= 2;

  const query = useQuery({
    queryKey: ['global-search', debounced],
    queryFn: () => searchGlobal(debounced),
    enabled,
    retry: false,
    staleTime: 0,
  });

  const openFullSearch = () => {
    if (trimmed.length >= 2) {
      navigate(`/search?q=${encodeURIComponent(trimmed)}`);
    }
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    openFullSearch();
  };

  const waitingDebounce = debounced !== trimmed;

  return (
    <form role="search" onSubmit={onSubmit} className="relative w-full max-w-xl">
      <label htmlFor="global-search-input" className="sr-only">
        Ricerca globale
      </label>
      <input
        id="global-search-input"
        type="search"
        value={term}
        onChange={(event) => setTerm(event.target.value)}
        placeholder="Cerca fornitori, prodotti, richieste, ordini, incidenti…"
        autoComplete="off"
        className="w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 shadow-sm outline-none placeholder:text-slate-400 focus:border-sky-500 focus:ring-2 focus:ring-sky-200"
      />
      {trimmed.length > 0 && (
        <div className="absolute left-0 right-0 top-full z-20 mt-2 max-h-96 overflow-y-auto rounded-lg border border-slate-200 bg-white p-4 shadow-lg">
          {trimmed.length < 2 ? (
            <p className="text-sm text-slate-500">Digita almeno 2 caratteri.</p>
          ) : waitingDebounce || debounced.length < 2 || query.isFetching ? (
            <p className="text-sm text-slate-500">Ricerca in corso…</p>
          ) : query.isError ? (
            <p role="alert" className="text-sm text-red-700">
              Ricerca non disponibile
              {query.error instanceof ApiError ? `: ${query.error.detail}` : '.'}
            </p>
          ) : query.data ? (
            <>
              <SearchResults data={query.data} />
              <button
                type="button"
                onClick={openFullSearch}
                className="mt-3 text-sm font-medium text-sky-700 hover:underline"
              >
                Apri la pagina dei risultati
              </button>
            </>
          ) : null}
        </div>
      )}
    </form>
  );
}
