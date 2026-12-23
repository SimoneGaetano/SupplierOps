import { BootLoader } from './BootLoader';

/**
 * Attesa a tutta pagina: si usa mentre si ricostruisce la sessione dal cookie di refresh.
 *
 * Stesso fondo della splash (blu notte, non il tema dell'applicazione): il passaggio dalla
 * schermata di avvio a questa attesa non cambia colore.
 */
export function FullPageLoading() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-night px-4">
      <BootLoader />
    </div>
  );
}
