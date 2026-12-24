import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';

import { ApiError } from '../api/client';

/**
 * Traduzione fra i nomi dei campi dell'API e quelli di react-hook-form.
 *
 * Il server nomina le righe come `lines[0].quantity`; react-hook-form usa i punti
 * (`lines.0.quantity`). Senza questa conversione un errore di validazione su una riga non
 * comparirebbe sotto il campo corrispondente.
 */
export function formPath(field: string): string {
  return field.replace(/\[(\d+)\]/g, '.$1');
}

/**
 * Riporta gli errori di campo di un `ProblemDetail` (`errors[]`) sotto i campi del form.
 *
 * `accepts` dice quali percorsi corrispondono a un campo del modulo: gli altri (per esempio un
 * errore sull'intera lista `lines`) restano nel riepilogo, dove si leggono per esteso.
 * Restituisce i messaggi non mappati.
 */
export function applyServerFieldErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  accepts: (path: string) => boolean,
): string[] {
  if (!(error instanceof ApiError) || !error.errors || error.errors.length === 0) {
    return [];
  }
  const unmatched: string[] = [];
  for (const fieldError of error.errors) {
    const path = formPath(fieldError.field);
    if (fieldError.field && accepts(path)) {
      setError(path as Path<T>, { type: 'server', message: fieldError.message });
    } else {
      unmatched.push(`${fieldError.field}: ${fieldError.message}`);
    }
  }
  return unmatched;
}

/**
 * Dice se l'errore va mostrato anche come riepilogo (`ProblemAlert`): gli errori di rete e quelli
 * senza campi sì; un `validation_failed` mappato per intero sotto i campi no.
 */
export function shouldShowSummary(error: unknown, unmatched: string[]): boolean {
  if (!(error instanceof ApiError)) {
    return true;
  }
  if (!error.errors || error.errors.length === 0) {
    return true;
  }
  return unmatched.length > 0;
}
