import type { ProblemDetail, WebTokenResponse } from './types';
import { getAccessToken, setAccessToken } from './session';

const WEB_AUTH_PREFIX = '/api/v1/auth/web';
const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';

/** Evento emesso quando la sessione non si riesce più a rinnovare: l'interfaccia torna al login. */
export const SESSION_EXPIRED_EVENT = 'supplierops:session-expired';

/** Errore di API con il contenuto del `ProblemDetail` (status, codice, messaggio, errori di campo). */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string | null;
  readonly detail: string;
  readonly errors: ProblemDetail['errors'];

  constructor(
    status: number,
    code: string | null,
    detail: string,
    errors?: ProblemDetail['errors'],
  ) {
    super(detail);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.detail = detail;
    this.errors = errors;
  }
}

/** Legge un cookie non `HttpOnly` (serve solo per il token CSRF a doppio invio). */
export function readCookie(name: string): string | null {
  const prefix = `${name}=`;
  const found = document.cookie.split('; ').find((part) => part.startsWith(prefix));
  return found ? decodeURIComponent(found.slice(prefix.length)) : null;
}

async function problemFrom(response: Response): Promise<ApiError> {
  let problem: Partial<ProblemDetail> | null = null;
  try {
    problem = (await response.json()) as Partial<ProblemDetail>;
  } catch {
    // Corpo non JSON: resta il messaggio generico con lo status HTTP.
  }
  const detail = problem?.detail ?? `Richiesta non riuscita (HTTP ${response.status})`;
  return new ApiError(response.status, problem?.code ?? null, detail, problem?.errors);
}

async function ensureCsrfCookie(): Promise<string> {
  const existing = readCookie(CSRF_COOKIE);
  if (existing) {
    return existing;
  }
  const response = await fetch(`${WEB_AUTH_PREFIX}/csrf`, {
    method: 'GET',
    credentials: 'include',
  });
  if (!response.ok) {
    throw await problemFrom(response);
  }
  const token = readCookie(CSRF_COOKIE);
  if (!token) {
    throw new ApiError(500, null, 'Token CSRF non disponibile');
  }
  return token;
}

let refreshInFlight: Promise<string> | null = null;

async function doRefresh(): Promise<string> {
  const csrfToken = await ensureCsrfCookie();
  const response = await fetch(`${WEB_AUTH_PREFIX}/refresh`, {
    method: 'POST',
    headers: { [CSRF_HEADER]: csrfToken },
    credentials: 'include',
  });
  if (!response.ok) {
    setAccessToken(null);
    throw await problemFrom(response);
  }
  const tokens = (await response.json()) as WebTokenResponse;
  setAccessToken(tokens.accessToken);
  return tokens.accessToken;
}

/**
 * Rinnova l'access token usando il cookie del refresh.
 *
 * Piu chiamate che scadono insieme condividono la stessa richiesta (single-flight): la rotazione
 * del refresh token invalida il precedente, quindi una seconda chiamata parallela fallirebbe.
 */
export function refreshAccessToken(): Promise<string> {
  if (refreshInFlight) {
    return refreshInFlight;
  }
  const attempt = doRefresh().finally(() => {
    if (refreshInFlight === attempt) {
      refreshInFlight = null;
    }
  });
  refreshInFlight = attempt;
  return attempt;
}

/** Login web: le credenziali viaggiano nel corpo, il refresh arriva in un cookie HttpOnly. */
export async function loginWeb(email: string, password: string): Promise<WebTokenResponse> {
  const response = await fetch(`${WEB_AUTH_PREFIX}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    credentials: 'include',
    body: JSON.stringify({ email, password }),
  });
  if (!response.ok) {
    throw await problemFrom(response);
  }
  const tokens = (await response.json()) as WebTokenResponse;
  setAccessToken(tokens.accessToken);
  return tokens;
}

/** Logout web: revoca la famiglia e cancella i cookie; l'esito non deve bloccare l'uscita. */
export async function logoutWeb(): Promise<void> {
  try {
    const csrfToken = await ensureCsrfCookie();
    await fetch(`${WEB_AUTH_PREFIX}/logout`, {
      method: 'POST',
      headers: { [CSRF_HEADER]: csrfToken },
      credentials: 'include',
    });
  } catch {
    // Anche se la rete cade, in memoria il token viene comunque dimenticato.
  } finally {
    setAccessToken(null);
  }
}

interface ApiRequestOptions {
  method?: string;
  body?: unknown;
  retryOnUnauthorized?: boolean;
  /** Segnale per annullare la richiesta dal browser (per esempio «Annulla attesa» in `/intake`). */
  signal?: AbortSignal;
}

/**
 * Chiamata alle API con l'access token in memoria.
 *
 * Su 401 prova una sola volta il refresh (single-flight), poi ripete la chiamata. Se il refresh
 * fallisce la sessione è persa: si emette l'evento di scadenza e si propaga l'errore. Le risposte
 * non riuscite diventano {@link ApiError} con il contenuto del `ProblemDetail`.
 */
export async function apiFetch<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  const { method = 'GET', body, retryOnUnauthorized = true, signal } = options;
  const headers = new Headers();
  const token = getAccessToken();
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  // Un `FormData` (il caricamento del PDF nel ponte di intake) non è JSON: il Content-Type lo
  // imposta il browser con il boundary del multipart. Forzare `application/json` romperebbe il
  // corpo; gli altri corpi restano JSON come sempre.
  const isFormData = body instanceof FormData;
  if (body !== undefined && !isFormData) {
    headers.set('Content-Type', 'application/json');
  }
  const requestBody: BodyInit | undefined =
    body === undefined ? undefined : body instanceof FormData ? body : JSON.stringify(body);
  const response = await fetch(path, {
    method,
    headers,
    body: requestBody,
    signal,
  });

  if (response.status === 401 && retryOnUnauthorized) {
    try {
      await refreshAccessToken();
    } catch {
      setAccessToken(null);
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
      throw new ApiError(401, 'unauthorized', 'Sessione scaduta: accedi di nuovo');
    }
    return apiFetch<T>(path, { ...options, retryOnUnauthorized: false });
  }

  if (!response.ok) {
    throw await problemFrom(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}
