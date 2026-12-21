import { useEffect, useState } from 'react';

/**
 * Restituisce il valore solo dopo che è rimasto fermo per `delayMs` millisecondi.
 *
 * Serve alla ricerca «mentre scrivi»: si chiama l'API quando l'utente smette di battere per un
 * attimo, non a ogni tasto. Cambiare il valore prima della scadenza annulla il timer precedente.
 */
export function useDebouncedValue<T>(value: T, delayMs: number): T {
  const [debounced, setDebounced] = useState(value);

  useEffect(() => {
    const handle = window.setTimeout(() => setDebounced(value), delayMs);
    return () => window.clearTimeout(handle);
  }, [value, delayMs]);

  return debounced;
}
