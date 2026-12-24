/**
 * Lettura dei numeri digitati nei campi di testo.
 *
 * Nel JSON i numeri viaggiano con il punto (`12.5`); in Italia si scrive con la virgola. Il campo
 * resta testo con `inputMode="decimal"` e qui si accetta l'uno o l'altro: la virgola è
 * un'abitudine di chi digita, non un formato di scambio. Valori negativi o testo non numerico
 * producono `null`, così la validazione può mostrare un messaggio invece di inviare `NaN`.
 */

/** Numero decimale non negativo da un campo di testo (`12,5` o `12.5` → `12.5`); `null` se non valido. */
export function parseDecimal(value: string): number | null {
  const normalized = value.trim().replace(',', '.');
  if (!/^\d+(\.\d+)?$/.test(normalized)) {
    return null;
  }
  const parsed = Number(normalized);
  return Number.isFinite(parsed) ? parsed : null;
}

/** Intero non negativo da un campo di testo (`3` → `3`); `null` se non valido. */
export function parseInteger(value: string): number | null {
  const normalized = value.trim();
  if (!/^\d+$/.test(normalized)) {
    return null;
  }
  const parsed = Number(normalized);
  return Number.isSafeInteger(parsed) ? parsed : null;
}
