/**
 * Dichiarazione minima del modulo `node:fs` per i test che leggono un file del repository
 * (per esempio il foglio di stile per verificare le regole `prefers-reduced-motion`).
 *
 * Il progetto non dipende da `@types/node`: questa dichiarazione copre l'unica funzione usata.
 */
declare module 'node:fs' {
  export function readFileSync(path: string | URL, encoding: 'utf8'): string;
}
