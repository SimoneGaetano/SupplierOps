import { Link } from 'react-router-dom';

import type { SearchItemResponse, SearchResponse, SearchSectionKey } from '../api/types';
import { formatText } from '../lib/format';

const SECTIONS: { key: SearchSectionKey; title: string }[] = [
  { key: 'suppliers', title: 'Fornitori' },
  { key: 'products', title: 'Prodotti' },
  { key: 'rfqs', title: 'Richieste di offerta' },
  { key: 'orders', title: 'Ordini' },
  { key: 'incidents', title: 'Incidenti' },
];

function ItemLabel({ item }: { item: SearchItemResponse }) {
  if (item.kind === 'SUPPLIER') {
    return (
      <Link className="font-medium text-sky-700 hover:underline" to={`/suppliers/${item.id}`}>
        {item.label}
      </Link>
    );
  }
  if (item.kind === 'PRODUCT') {
    return (
      <Link className="font-medium text-sky-700 hover:underline" to={`/products/${item.id}`}>
        {item.label}
      </Link>
    );
  }
  // Richieste, ordini e incidenti arrivano con la parte transazionale (M14): qui si leggono soltanto.
  return <span className="font-medium text-slate-800">{item.label}</span>;
}

/** Risultati della ricerca globale: cinque sezioni, ognuna con il proprio totale. */
export function SearchResults({ data }: { data: SearchResponse }) {
  const hasResults = SECTIONS.some((section) => data[section.key].total > 0);
  if (!hasResults) {
    return <p className="text-sm text-slate-500">Nessun risultato per «{data.query}».</p>;
  }

  return (
    <div className="space-y-4">
      {SECTIONS.map(({ key, title }) => {
        const section = data[key];
        if (section.total === 0) {
          return null;
        }
        return (
          <section key={key} aria-label={title}>
            <h3 className="mb-1 text-xs font-semibold uppercase tracking-wide text-slate-500">
              {title} · {section.total}
            </h3>
            <ul className="space-y-1 text-sm">
              {section.items.map((item) => (
                <li key={`${item.kind}-${item.id}`} className="flex flex-wrap gap-x-2">
                  <ItemLabel item={item} />
                  <span className="text-slate-600">{formatText(item.detail)}</span>
                  <span className="text-slate-400">· {item.status}</span>
                </li>
              ))}
            </ul>
            {section.total > section.items.length && (
              <p className="mt-1 text-xs text-slate-500">
                … e altri {section.total - section.items.length} risultati
              </p>
            )}
          </section>
        );
      })}
    </div>
  );
}
