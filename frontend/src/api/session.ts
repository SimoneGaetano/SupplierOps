/**
 * Access token in memoria, e solo in memoria.
 *
 * Nessuna scrittura in `localStorage`, `sessionStorage` o cookie: ricaricando la pagina il token
 * sparisce e la sessione si ricostruisce con il refresh token, che vive in un cookie `HttpOnly`
 * che il JavaScript non può leggere. Questo modulo è l'unico punto in cui il token viene scritto.
 */

let accessToken: string | null = null;

export function getAccessToken(): string | null {
  return accessToken;
}

export function setAccessToken(token: string | null): void {
  accessToken = token;
}
