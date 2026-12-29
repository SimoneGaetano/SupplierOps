import { afterEach, describe, expect, it, vi } from 'vitest';

import { apiFetch, refreshAccessToken } from './client';
import { getAccessToken, setAccessToken } from './session';

function jsonResponse(status: number, body: unknown) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

describe('client API', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('su 401 rinnova una sola volta anche con più chiamate in parallelo (single-flight)', async () => {
    const fetchMock = vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/api/v1/auth/web/refresh')) {
        return Promise.resolve(
          jsonResponse(200, { accessToken: 'token-nuovo', tokenType: 'Bearer', expiresIn: 900 }),
        );
      }
      const authorization = new Headers(init?.headers).get('Authorization');
      if (authorization === 'Bearer token-nuovo') {
        return Promise.resolve(jsonResponse(200, { ok: true }));
      }
      return Promise.resolve(
        jsonResponse(401, {
          status: 401,
          code: 'unauthorized',
          detail: 'Autenticazione richiesta',
        }),
      );
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.spyOn(document, 'cookie', 'get').mockReturnValue('XSRF-TOKEN=csrf-di-prova');

    setAccessToken('token-scaduto');

    const [first, second] = await Promise.all([
      apiFetch<{ ok: boolean }>('/api/v1/suppliers'),
      apiFetch<{ ok: boolean }>('/api/v1/products'),
    ]);

    expect(first).toEqual({ ok: true });
    expect(second).toEqual({ ok: true });
    const refreshCalls = fetchMock.mock.calls.filter(([input]) =>
      String(input).endsWith('/api/v1/auth/web/refresh'),
    );
    expect(refreshCalls).toHaveLength(1);
    expect(getAccessToken()).toBe('token-nuovo');
  });

  it('propaga il ProblemDetail come ApiError con codice e messaggio', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValue(
        jsonResponse(404, { status: 404, code: 'not_found', detail: 'Fornitore non trovato' }),
      );
    vi.stubGlobal('fetch', fetchMock);
    setAccessToken('token-valido');

    await expect(apiFetch('/api/v1/suppliers/x')).rejects.toMatchObject({
      status: 404,
      code: 'not_found',
      detail: 'Fornitore non trovato',
    });
  });

  it('con FormData non forza application/json: il boundary del multipart lo mette il browser', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValue(jsonResponse(201, { offerId: 'offer-9', status: 'DRAFT' }));
    vi.stubGlobal('fetch', fetchMock);
    setAccessToken('token-valido');
    const form = new FormData();
    form.append('file', new File(['%PDF-1.4'], 'documento.pdf', { type: 'application/pdf' }));

    const result = await apiFetch<{ offerId: string }>('/api/v1/intake/bridge/offers', {
      method: 'POST',
      body: form,
    });

    expect(result).toEqual({ offerId: 'offer-9', status: 'DRAFT' });
    const [url, init] = fetchMock.mock.calls[0];
    expect(String(url)).toBe('/api/v1/intake/bridge/offers');
    const headers = new Headers(init?.headers);
    expect(headers.get('Content-Type')).toBeNull();
    expect(headers.get('Authorization')).toBe('Bearer token-valido');
    expect(init?.body).toBe(form);
  });

  it('conserva in memoria il token rinnovato senza scrivere storage o cookie', async () => {
    const setItem = vi.spyOn(Storage.prototype, 'setItem');
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse(200, {
          accessToken: 'token-rinnovato',
          tokenType: 'Bearer',
          expiresIn: 900,
        }),
      ),
    );
    vi.spyOn(document, 'cookie', 'get').mockReturnValue('XSRF-TOKEN=csrf-di-prova');

    const token = await refreshAccessToken();

    expect(token).toBe('token-rinnovato');
    expect(getAccessToken()).toBe('token-rinnovato');
    expect(setItem).not.toHaveBeenCalled();
  });
});
