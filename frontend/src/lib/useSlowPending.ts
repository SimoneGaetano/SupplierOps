import { useEffect, useState } from 'react';

/**
 * True solo se `active` resta vero per più di `delayMs` millisecondi.
 *
 * Serve agli avvisi di attesa lunga: sul piano gratuito dell'hosting il servizio può essere in
 * riattivazione e la prima richiesta può aspettare decine di secondi. Un avviso immediato
 * comparirebbe anche per una risposta in 200 ms; questo ritardo lo fa vedere solo quando l'attesa
 * è davvero anomala. Se l'attesa finisce prima, il timer viene annullato e l'avviso non compare.
 */
export function useSlowPending(active: boolean, delayMs = 4000): boolean {
  const [slow, setSlow] = useState(false);

  useEffect(() => {
    if (!active || delayMs === Number.POSITIVE_INFINITY) {
      setSlow(false);
      return;
    }
    const handle = window.setTimeout(() => setSlow(true), delayMs);
    return () => window.clearTimeout(handle);
  }, [active, delayMs]);

  return slow;
}
