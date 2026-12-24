import { Link } from 'react-router-dom';

import type { SearchItemResponse, SearchResponse, SearchSectionKey } from '../../api/types';
import { formatText } from '../../lib/format';

interface Section {
  key: SearchSectionKey;
  title: string;
  /** Elenco corrispondente, quando esiste in questa versione: «Vedi tutti» porta lì con `q`. */
  listTo?: string;
  listLabel?: string;
}

const SECTIONS: Section[] = [
  {
    key: 'suppliers',
    title: 'Fornitori',
    listTo: '/suppliers',
    listLabel: 'Vedi tutti i fornitori',
  },
  { key: 'products', title: 'Prodotti', listTo: '/products', listLabel: 'Vedi tutti i prodotti' },
  {
    key: 'rfqs',
    title: 'Richieste di offerta',
    listTo: '/rfqs',
    listLabel: 'Vedi tutte le richieste',
  },
  { key: 'orders', title: 'Ordini', listTo: '/orders', listLabel: 'Vedi tutti gli ordini' },
  { key: 'incidents', title: 'Incidenti' },
];

function ItemLabel({ item, onNavigate }: { item: SearchItemResponse; onNavigate?: () => void }) {
  if (item.kind === 'SUPPLIER') {
    return (
      <Link
        className="font-medium text-primary-ink hover:underline"
        to={`/suppliers/${item.id}`}
        onClick={onNavigate}
      >
        {item.label}
      </Link>
    );
  }
  if (item.kind === 'PRODUCT') {
    return (
      <Link
        className="font-medium text-primary-ink hover:underline"
        to={`/products/${item.id}`}
        onClick={onNavigate}
      >
        {item.label}
      </Link>
    );
  }
  if (item.kind === 'RFQ') {
    return (
      <Link
        className="font-medium text-primary-ink hover:underline"
        to={`/rfqs/${item.id}`}
        onClick={onNavigate}
      >
        {item.label}
      </Link>
    );
  }
  if (item.kind === 'ORDER') {
    return (
      <Link
        className="font-medium text-primary-ink hover:underline"
        to={`/orders/${item.id}`}
        onClick={onNavigate}
      >
        {item.label}
      </Link>
    );
  }
  // Gli incidenti si apriranno con M14.5: qui si leggono soltanto.
  return <span className="font-medium text-text">{item.label}</span>;
}

interface SearchResultsProps {
  data: SearchResponse;
  /** Chiamata quando si sceglie un risultato o «Vedi tutti» (chiude il pannello, se è un overlay). */
  onNavigate?: () => void;
}

/**
 * Risultati della ricerca globale: cinque sezioni, ognuna con il proprio totale.
 *
 * L'API restituisce al massimo 5 voci per sezione; dove esiste un elenco (fornitori, prodotti,
 * richieste, ordini) «Vedi tutti» porta all'elenco filtrato con lo stesso `q`. Gli incidenti non
 * hanno ancora una pagina (M14.5): si dice solo quanti risultati restano.
 */
export function SearchResults({ data, onNavigate }: SearchResultsProps) {
  const hasResults = SECTIONS.some((section) => data[section.key].total > 0);
  if (!hasResults) {
    return <p className="text-sm text-text-muted">Nessun risultato per «{data.query}».</p>;
  }
  const query = encodeURIComponent(data.query);

  return (
    <div className="space-y-4">
      {SECTIONS.map(({ key, title, listTo, listLabel }) => {
        const section = data[key];
        if (section.total === 0) {
          return null;
        }
        return (
          <section key={key} aria-label={title}>
            <h3 className="mb-1 text-[11px] font-semibold tracking-wide text-text-muted uppercase">
              {title} · {section.total}
            </h3>
            <ul className="space-y-1 text-sm">
              {section.items.map((item) => (
                <li
                  key={`${item.kind}-${item.id}`}
                  className="flex flex-wrap items-baseline gap-x-2"
                >
                  <ItemLabel item={item} onNavigate={onNavigate} />
                  <span className="text-text-muted">{formatText(item.detail)}</span>
                  <span className="text-text-muted">· {item.status}</span>
                </li>
              ))}
            </ul>
            {listTo ? (
              <Link
                to={`${listTo}?q=${query}`}
                onClick={onNavigate}
                className="mt-1 inline-block text-xs font-medium text-primary-ink hover:underline"
              >
                {listLabel} ({section.total})
              </Link>
            ) : (
              section.total > section.items.length && (
                <p className="mt-1 text-xs text-text-muted">
                  … e altri {section.total - section.items.length} risultati
                </p>
              )
            )}
          </section>
        );
      })}
    </div>
  );
}
