import { useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'react-router-dom';

import { searchGlobal } from '../api/endpoints';
import { ProblemAlert } from '../components/ProblemAlert';
import { SearchResults } from '../components/SearchResults';

/** Pagina dei risultati della ricerca globale (`/search?q=…`); la barra sta nell'intestazione. */
export function SearchPage() {
  const [params] = useSearchParams();
  const q = (params.get('q') ?? '').trim();
  const enabled = q.length >= 2;

  const query = useQuery({
    queryKey: ['global-search', q],
    queryFn: () => searchGlobal(q),
    enabled,
  });

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold tracking-tight text-slate-900">Ricerca globale</h1>

      {!enabled && (
        <p className="text-slate-600">
          Scrivi almeno due caratteri nella barra di ricerca in alto e premi Invio.
        </p>
      )}

      {enabled && query.isLoading && <p role="status">Ricerca in corso…</p>}

      {enabled && query.isError && <ProblemAlert error={query.error} />}

      {enabled && query.data && <SearchResults data={query.data} />}
    </div>
  );
}
