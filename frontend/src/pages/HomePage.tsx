import { Link } from 'react-router-dom';

import { useAuth } from '../auth/AuthContext';
import {
  IconChart,
  IconOrders,
  IconProducts,
  IconRfq,
  IconSuppliers,
} from '../components/ui/icons';

const AREAS = [
  {
    to: '/suppliers',
    title: 'Fornitori',
    description: 'Anagrafica condivisa, contatti e stato attivo/inattivo.',
    Icon: IconSuppliers,
  },
  {
    to: '/products',
    title: 'Prodotti',
    description: 'Catalogo articoli con SKU, unità di misura e stato.',
    Icon: IconProducts,
  },
  {
    to: '/rfqs',
    title: 'Richieste di offerta',
    description: 'Bozze, invio ai fornitori, offerte ricevute, confronto e selezione.',
    Icon: IconRfq,
  },
  {
    to: '/orders',
    title: 'Ordini',
    description:
      "Ordini nati dall'offerta selezionata: invio in approvazione, approvazione, annullamento.",
    Icon: IconOrders,
  },
  {
    to: '/reports',
    title: 'KPI fornitori',
    description: 'Quattro indicatori per fornitore, con numeratore e denominatore.',
    Icon: IconChart,
  },
];

/**
 * Panoramica: saluto e collegamenti alle aree che esistono davvero.
 *
 * Nessun dato nuovo: i numeri stanno nelle schermate di elenco e dettaglio. Consegne, incidenti e
 * utenti non hanno ancora una pagina (M14.5) e non si annunciano come card.
 */
export function HomePage() {
  const { user } = useAuth();

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-text">
          Ciao, {user?.fullName ?? 'utente'}
        </h1>
        <p className="mt-1 max-w-2xl text-sm text-text-muted">
          Da qui gestisci il ciclo di approvvigionamento: richieste di offerta, confronto delle
          offerte, selezione e ordini con approvazione. Apri la ricerca con Ctrl/⌘K per cercare
          mentre scrivi fra fornitori, prodotti, richieste, ordini e incidenti.
        </p>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {AREAS.map(({ to, title, description, Icon }) => (
          <Link
            key={to}
            to={to}
            className="group rounded-xl border border-border bg-surface p-5 transition-colors hover:border-primary-ink/40 hover:bg-primary-soft/40"
          >
            <span className="inline-flex size-10 items-center justify-center rounded-lg bg-surface-muted text-text-muted group-hover:text-primary-ink">
              <Icon className="size-5" />
            </span>
            <h2 className="mt-3 text-base font-semibold text-text">{title}</h2>
            <p className="mt-1 text-sm text-text-muted">{description}</p>
          </Link>
        ))}
      </div>

      <p className="text-xs text-text-muted">
        Consegne, incidenti, gestione utenti per gli amministratori e scrittura delle anagrafiche
        arriveranno con la parte successiva dell&apos;interfaccia.
      </p>
    </div>
  );
}
