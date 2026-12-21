import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { ApiError } from '../api/client';
import { searchGlobal } from '../api/endpoints';
import type { SearchResponse } from '../api/types';
import { SearchBar } from './SearchBar';

vi.mock('../api/endpoints', () => ({
  searchGlobal: vi.fn(),
}));

const searchGlobalMock = vi.mocked(searchGlobal);

function emptySection() {
  return { items: [], total: 0 };
}

function response(query: string, overrides: Partial<SearchResponse> = {}): SearchResponse {
  return {
    query,
    suppliers: emptySection(),
    products: emptySection(),
    rfqs: emptySection(),
    orders: emptySection(),
    incidents: emptySection(),
    ...overrides,
  };
}

function renderBar(debounceMs = 30) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <SearchBar debounceMs={debounceMs} />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const wait = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

describe('SearchBar', () => {
  beforeEach(() => {
    searchGlobalMock.mockReset();
  });

  it("non chiama l'API con meno di 2 caratteri", async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('a'));
    renderBar();

    await user.type(screen.getByLabelText('Ricerca globale'), 'a');
    await wait(90);

    expect(searchGlobalMock).not.toHaveBeenCalled();
    expect(screen.getByText('Digita almeno 2 caratteri.')).toBeInTheDocument();
  });

  it('aspetta la pausa di battitura (debounce) e chiama una volta con il termine intero', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('ronchi'));
    renderBar();

    await user.type(screen.getByLabelText('Ricerca globale'), 'ronchi');

    // Prima della pausa nessuna chiamata: il debounce sta ancora aspettando.
    expect(searchGlobalMock).not.toHaveBeenCalled();
    await waitFor(() => expect(searchGlobalMock).toHaveBeenCalledTimes(1));
    expect(searchGlobalMock).toHaveBeenCalledWith('ronchi');
  });

  it('mostra sezioni, totali e «nessun risultato»', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(
      response('alfa', {
        suppliers: {
          total: 2,
          items: [
            {
              id: 's1',
              kind: 'SUPPLIER',
              label: 'Alfa Srl',
              detail: 'IT11111111111',
              status: 'ACTIVE',
            },
            {
              id: 's2',
              kind: 'SUPPLIER',
              label: 'Beta Alfa',
              detail: 'IT22222222222',
              status: 'INACTIVE',
            },
          ],
        },
      }),
    );
    renderBar();

    await user.type(screen.getByLabelText('Ricerca globale'), 'alfa');

    expect(await screen.findByText('Fornitori · 2')).toBeInTheDocument();
    expect(screen.getByText('Alfa Srl')).toBeInTheDocument();
    expect(screen.getByText('IT11111111111')).toBeInTheDocument();
  });

  it('mostra «Nessun risultato» quando tutte le sezioni sono vuote', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('zzz'));
    renderBar();

    await user.type(screen.getByLabelText('Ricerca globale'), 'zzz');

    expect(await screen.findByText('Nessun risultato per «zzz».')).toBeInTheDocument();
  });

  it("un errore dell'API non rompe la pagina", async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockRejectedValue(new ApiError(500, 'internal_error', 'Errore interno'));
    renderBar();

    const input = screen.getByLabelText('Ricerca globale');
    await user.type(input, 'errore');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ricerca non disponibile: Errore interno',
    );
    expect(input).toBeInTheDocument();
    expect(screen.getByRole('search')).toBeInTheDocument();
  });
});
