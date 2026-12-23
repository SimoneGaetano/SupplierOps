import { useIsFetching } from '@tanstack/react-query';

import { useSlowPending } from '../../lib/useSlowPending';
import { IconInfo } from '../ui/icons';

/**
 * Avviso discreto quando il servizio tarda a rispondere.
 *
 * Sul piano gratuito dell'hosting l'applicazione va in pausa dopo un po' di inattività: la prima
 * richiesta può aspettare decine di secondi. Qui si guarda se ci sono richieste in corso da più di
 * 4 secondi (`useIsFetching` conta quelle di TanStack Query); l'avviso sparisce da solo quando la
 * risposta arriva. Non promette tempi che il browser non può conoscere.
 */
export function ServiceWakeNotice() {
  const fetching = useIsFetching();
  const slow = useSlowPending(fetching > 0, 4000);

  if (!slow) {
    return null;
  }

  return (
    <div
      role="status"
      className="flex items-start gap-2 border-b border-info/30 bg-info-soft px-4 py-2 text-xs text-text lg:px-8"
    >
      <IconInfo className="mt-0.5 size-4 shrink-0 text-info" />
      <p>
        <span className="font-semibold">Il servizio si sta riattivando…</span>{' '}
        <span className="text-text-muted">
          la prima richiesta dopo una pausa può richiedere fino a un minuto.
        </span>
      </p>
    </div>
  );
}
