import { useSearchParams } from 'react-router-dom';

import { SearchPanel } from '../components/search/SearchPanel';
import { Card } from '../components/ui/Card';
import { PageHeader } from '../components/ui/PageHeader';

/**
 * Pagina dei risultati della ricerca globale (`/search?q=…`).
 *
 * È lo stesso pannello dell'overlay (Ctrl/⌘K), in pagina: campo, chip di sezione e cinque
 * sezioni. Il testo arriva da `q`; cambiarlo qui non riscrive l'indirizzo, mentre il collegamento
 * «Apri la pagina dei risultati» dell'overlay porta qui con il termine già pronto.
 */
export function SearchPage() {
  const [params] = useSearchParams();
  const q = (params.get('q') ?? '').trim();

  return (
    <div className="space-y-6">
      <PageHeader
        title="Ricerca globale"
        description="Fornitori, prodotti, richieste di offerta, ordini e incidenti: al massimo 5 voci per sezione."
      />
      <Card className="p-4 sm:p-6">
        <SearchPanel key={q} initialQuery={q} autoFocus={q === ''} />
      </Card>
    </div>
  );
}
