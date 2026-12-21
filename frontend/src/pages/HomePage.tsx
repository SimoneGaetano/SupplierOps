import { Link } from 'react-router-dom';

import { useAuth } from '../auth/AuthContext';

const CARDS = [
  {
    to: '/suppliers',
    title: 'Fornitori',
    description: 'Anagrafica condivisa, contatti e stato attivo/inattivo.',
  },
  {
    to: '/products',
    title: 'Prodotti',
    description: 'Catalogo articoli con SKU, unità di misura e stato.',
  },
  {
    to: '/reports',
    title: 'KPI',
    description: 'Quattro indicatori per fornitore, con numeratore e denominatore.',
  },
];

/** Pagina iniziale: accesso rapido alle aree di consultazione. */
export function HomePage() {
  const { user } = useAuth();

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Ciao, {user?.fullName ?? 'utente'}
        </h1>
        <p className="mt-1 text-slate-600">
          Questa è la parte di consultazione di SupplierOps: usa la barra di ricerca in alto per
          cercare mentre scrivi fra fornitori, prodotti, richieste di offerta, ordini e incidenti.
        </p>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {CARDS.map((card) => (
          <Link
            key={card.to}
            to={card.to}
            className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-sky-300 hover:shadow"
          >
            <h2 className="text-lg font-semibold text-slate-900">{card.title}</h2>
            <p className="mt-1 text-sm text-slate-600">{card.description}</p>
          </Link>
        ))}
      </div>

      <p className="text-xs text-slate-500">
        In questa versione si consulta soltanto: richieste di offerta, offerte, ordini, consegne e
        utenti si gestiranno nella parte successiva dell&apos;interfaccia.
      </p>
    </div>
  );
}
