import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { ApiError } from '../../api/client';
import { searchGlobal } from '../../api/endpoints';
import type { SearchResponse } from '../../api/types';
import { AuthContext, type AuthContextValue } from '../../auth/AuthContext';
import { userWithRoles } from '../../test/helpers';
import { SearchPanel } from './SearchPanel';

vi.mock('../../api/endpoints', () => ({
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

function renderPanel(debounceMs = 30, roles: string[] = ['BUYER']) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } });
  const auth: AuthContextValue = {
    status: 'authenticated',
    user: userWithRoles(roles),
    login: vi.fn(),
    logout: vi.fn().mockResolvedValue(undefined),
    updateCurrentUser: vi.fn(),
  };
  return render(
    <QueryClientProvider client={client}>
      <AuthContext.Provider value={auth}>
        <MemoryRouter>
          <SearchPanel debounceMs={debounceMs} />
        </MemoryRouter>
      </AuthContext.Provider>
    </QueryClientProvider>,
  );
}

const wait = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

describe('SearchPanel', () => {
  beforeEach(() => {
    searchGlobalMock.mockReset();
  });

  it('parte già dal primo carattere: una sola lettera basta per cercare', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('a'));
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'a');

    await waitFor(() => expect(searchGlobalMock).toHaveBeenCalledTimes(1));
    expect(searchGlobalMock).toHaveBeenCalledWith('a', undefined);
    // Niente soglia: appena si scrive sparisce anche il suggerimento iniziale.
    expect(screen.queryByText(/Scrivi per cercare/)).not.toBeInTheDocument();
    await wait(90);
    expect(searchGlobalMock).toHaveBeenCalledTimes(1);
  });

  it('aspetta la pausa di battitura (debounce) e chiama una volta con il termine intero', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('ronchi'));
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'ronchi');

    // Prima della pausa nessuna chiamata: il debounce sta ancora aspettando.
    expect(searchGlobalMock).not.toHaveBeenCalled();
    await waitFor(() => expect(searchGlobalMock).toHaveBeenCalledTimes(1));
    expect(searchGlobalMock).toHaveBeenCalledWith('ronchi', undefined);
  });

  it('mostra sezioni, totali e il «Vedi tutti» verso l’elenco filtrato', async () => {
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
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'alfa');

    expect(await screen.findByText('Fornitori · 2')).toBeInTheDocument();
    expect(screen.getByText('Alfa Srl')).toBeInTheDocument();
    expect(screen.getByText('IT11111111111')).toBeInTheDocument();

    // L'API dà al massimo 5 voci per sezione: «Vedi tutti» porta all'elenco filtrato con `q`.
    const seeAll = screen.getByRole('link', { name: 'Vedi tutti i fornitori (2)' });
    expect(seeAll).toHaveAttribute('href', '/suppliers?q=alfa');
  });

  it('mostra «Nessun risultato» quando tutte le sezioni sono vuote', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('zzz'));
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'zzz');

    expect(await screen.findByText('Nessun risultato per «zzz».')).toBeInTheDocument();
  });

  it('cerca anche fra pagine e impostazioni: «password» porta a Cambio password', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('password'));
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'password');

    expect(await screen.findByText(/Pagine e impostazioni/)).toBeInTheDocument();
    const link = screen.getByRole('link', { name: 'Cambio password' });
    expect(link).toHaveAttribute('href', '/settings#sicurezza');
    // Le pagine dell'app sono risultati veri: niente «Nessun risultato» anche se l'API non trova nulla.
    expect(screen.queryByText(/Nessun risultato/)).not.toBeInTheDocument();
  });

  it('«impostazioni» e «tema» trovano la pagina e la sezione giuste', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('tema'));
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'tema');

    expect(await screen.findByRole('link', { name: 'Aspetto e interfaccia' })).toHaveAttribute(
      'href',
      '/settings#aspetto',
    );
  });

  it('le voci riservate agli amministratori compaiono solo per un ADMIN', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('utenti'));

    const buyerView = renderPanel(30, ['BUYER']);
    await user.type(screen.getByLabelText('Ricerca globale'), 'utenti');
    expect(await screen.findByText('Nessun risultato per «utenti».')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Utenti' })).not.toBeInTheDocument();
    buyerView.unmount();

    renderPanel(30, ['ADMIN']);
    await user.type(screen.getByLabelText('Ricerca globale'), 'utenti');
    expect(await screen.findByRole('link', { name: 'Utenti' })).toHaveAttribute('href', '/users');
  });

  it('i chip passano la sezione all’API come parametro types', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(response('alfa'));
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'alfa');
    await waitFor(() => expect(searchGlobalMock).toHaveBeenCalledWith('alfa', undefined));

    const suppliersChip = screen.getByRole('button', { name: 'Fornitori' });
    await user.click(suppliersChip);

    await waitFor(() => expect(searchGlobalMock).toHaveBeenCalledWith('alfa', ['suppliers']));
    expect(suppliersChip).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: 'Tutte' })).toHaveAttribute('aria-pressed', 'false');

    await user.click(screen.getByRole('button', { name: 'Tutte' }));
    await waitFor(() => expect(searchGlobalMock).toHaveBeenLastCalledWith('alfa', undefined));
  });

  it("un errore dell'API non rompe la pagina", async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockRejectedValue(new ApiError(500, 'internal_error', 'Errore interno'));
    renderPanel();

    const input = screen.getByLabelText('Ricerca globale');
    await user.type(input, 'errore');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Ricerca non disponibile');
    expect(alert).toHaveTextContent('Errore interno');
    expect(alert).toHaveTextContent('internal_error');
    expect(input).toBeInTheDocument();
    expect(screen.getByRole('search')).toBeInTheDocument();
  });

  it('richieste e ordini sono collegati al dettaglio, «Vedi tutti» porta agli elenchi filtrati', async () => {
    const user = userEvent.setup();
    searchGlobalMock.mockResolvedValue(
      response('officina', {
        rfqs: {
          total: 3,
          items: [
            {
              id: 'rfq-1',
              kind: 'RFQ',
              label: 'RFQ-2026-000001',
              detail: 'Servizi di officina',
              status: 'SENT',
            },
          ],
        },
        orders: {
          total: 1,
          items: [
            {
              id: 'order-1',
              kind: 'ORDER',
              label: 'PO-2026-000001',
              detail: 'Forniture Gamma S.r.l.',
              status: 'APPROVED',
            },
          ],
        },
        incidents: {
          total: 2,
          items: [
            {
              id: 'incident-1',
              kind: 'INCIDENT',
              label: 'Ritardo nella consegna',
              detail: null,
              status: 'OPEN',
            },
          ],
        },
      }),
    );
    renderPanel();

    await user.type(screen.getByLabelText('Ricerca globale'), 'officina');

    expect(await screen.findByText('Richieste di offerta · 3')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'RFQ-2026-000001' })).toHaveAttribute(
      'href',
      '/rfqs/rfq-1',
    );
    expect(screen.getByRole('link', { name: 'Vedi tutte le richieste (3)' })).toHaveAttribute(
      'href',
      '/rfqs?q=officina',
    );
    expect(screen.getByRole('link', { name: 'PO-2026-000001' })).toHaveAttribute(
      'href',
      '/orders/order-1',
    );
    expect(screen.getByRole('link', { name: 'Vedi tutti gli ordini (1)' })).toHaveAttribute(
      'href',
      '/orders?q=officina',
    );
    // Gli incidenti aprono il dettaglio; l'elenco non ha un filtro testuale, quindi niente «Vedi tutti».
    expect(screen.getByRole('link', { name: 'Ritardo nella consegna' })).toHaveAttribute(
      'href',
      '/incidents/incident-1',
    );
    expect(screen.getByText('… e altri 1 risultati')).toBeInTheDocument();
  });
});
