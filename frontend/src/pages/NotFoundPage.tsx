import { EmptyState } from '../components/ui/EmptyState';
import { IconSearchEmpty } from '../components/ui/icons';

/** Rotta sconosciuta: pagina «non trovata» dentro la struttura dell'applicazione. */
export function NotFoundPage() {
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold tracking-tight text-text">Pagina non trovata</h1>
      <EmptyState
        icon={<IconSearchEmpty className="size-8" />}
        title="L'indirizzo richiesto non corrisponde a una schermata"
        description="Controlla l'indirizzo oppure torna alle aree di consultazione."
        actionLabel="Torna alla panoramica"
        to="/"
      />
    </div>
  );
}
