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
