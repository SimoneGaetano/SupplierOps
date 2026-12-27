/**
 * Testo facoltativo di un modulo: vuoto o di soli spazi diventa `null`.
 *
 * L'API distingue «campo assente» da «campo da svuotare» con la stringa vuota; i moduli mandano
 * `null` per i campi facoltativi non compilati e `""` quando l'utente li svuota. Questa funzione
 * serve per la creazione (dove il campo vuoto è semplicemente assente) e per i campi facoltativi
 * che non hanno bisogno di distinguere i due casi.
 */
export function nullIfBlank(value: string | null | undefined): string | null {
  if (value === null || value === undefined) {
    return null;
  }
  const trimmed = value.trim();
  return trimmed === '' ? null : trimmed;
}
