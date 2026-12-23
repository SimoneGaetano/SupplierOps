/** Unisce classi CSS ignorando i valori falsi: evita stringhe con «false» o spazi doppi. */
export function cx(...parts: Array<string | false | null | undefined>): string {
  return parts.filter(Boolean).join(' ');
}
