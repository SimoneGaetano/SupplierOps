import { Link } from 'react-router-dom';

/** Rotta sconosciuta: pagina «non trovata» dentro la struttura dell'applicazione. */
export function NotFoundPage() {
  return (
    <div className="space-y-3">
      <h1 className="text-2xl font-bold tracking-tight text-slate-900">Pagina non trovata</h1>
      <p className="text-slate-600">L&apos;indirizzo richiesto non corrisponde a una schermata.</p>
      <Link to="/" className="font-medium text-sky-700 hover:underline">
        Torna alla panoramica
      </Link>
    </div>
  );
}
