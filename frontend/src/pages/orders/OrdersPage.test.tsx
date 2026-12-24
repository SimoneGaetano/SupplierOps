import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { listOrders } from '../../api/endpoints';
import { orderSummary, pageOf } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { OrdersPage } from './OrdersPage';

vi.mock('../../api/endpoints', () => ({ listOrders: vi.fn() }));

const listOrdersMock = vi.mocked(listOrders);

describe('OrdersPage', () => {
  beforeEach(() => {
    listOrdersMock.mockReset();
  });

  it('mostra gli ordini con stato, adempimento, totale e collegamento al dettaglio', async () => {
    listOrdersMock.mockResolvedValue(
      pageOf([orderSummary({ status: 'APPROVED', fulfillmentStatus: 'PARTIALLY_RECEIVED' })]),
    );
    renderScreen(<OrdersPage />, { path: '/orders', route: '/orders' });

    expect(await screen.findByRole('link', { name: 'PO-2026-000001' })).toHaveAttribute(
      'href',
      '/orders/order-1',
    );
    expect(screen.getByText('Forniture Gamma S.r.l.')).toBeInTheDocument();
    // «Approvato» compare anche fra le opzioni del filtro di stato.
    expect(screen.getAllByText('Approvato').length).toBeGreaterThan(0);
    expect(screen.getByText('Parzialmente ricevuto')).toBeInTheDocument();
    expect(screen.getAllByText(/1\.?250,50\s?€/).length).toBeGreaterThan(0);
    // Nessun pulsante di creazione: l'ordine nasce solo dall'offerta selezionata.
    expect(screen.queryByRole('link', { name: /Nuovo ordine/i })).not.toBeInTheDocument();
    expect(listOrdersMock).toHaveBeenCalledWith({
      page: 0,
      size: 10,
      q: undefined,
      status: undefined,
      sort: 'createdAt,desc',
    });
  });

  it('filtra per stato e «Rimuovi i filtri» azzera il filtro', async () => {
    const user = userEvent.setup();
    listOrdersMock.mockImplementation((params) =>
      Promise.resolve(params.status === 'REJECTED' ? pageOf([]) : pageOf([orderSummary()])),
    );
    renderScreen(<OrdersPage />, { path: '/orders', route: '/orders' });

    expect(await screen.findByRole('link', { name: 'PO-2026-000001' })).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Stato'), 'REJECTED');

    expect(
      await screen.findByText('Non ci sono ordini che corrispondono ai filtri selezionati.'),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(listOrdersMock).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: 'REJECTED' }),
      ),
    );

    await user.click(screen.getByRole('button', { name: 'Rimuovi i filtri' }));
    expect(await screen.findByRole('link', { name: 'PO-2026-000001' })).toBeInTheDocument();
    await waitFor(() =>
      expect(listOrdersMock).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: undefined }),
      ),
    );
  });

  it('legge il termine q dall’indirizzo', async () => {
    listOrdersMock.mockResolvedValue(pageOf([]));
    renderScreen(<OrdersPage />, { path: '/orders', route: '/orders?q=gamma' });

    expect(screen.getByLabelText('Cerca per numero o fornitore')).toHaveValue('gamma');
    await waitFor(() =>
      expect(listOrdersMock).toHaveBeenCalledWith(expect.objectContaining({ q: 'gamma' })),
    );
    expect(
      await screen.findByText('Non ci sono ordini che corrispondono ai filtri selezionati.'),
    ).toBeInTheDocument();
  });

  it('un errore mostra il codice vero e «Riprova» ricarica', async () => {
    const user = userEvent.setup();
    listOrdersMock
      .mockRejectedValueOnce(apiError(403, 'access_denied', 'Accesso negato'))
      .mockResolvedValueOnce(pageOf([orderSummary()]));
    renderScreen(<OrdersPage />, { path: '/orders', route: '/orders' });

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Impossibile caricare gli ordini');
    expect(alert).toHaveTextContent('access_denied');

    await user.click(screen.getByRole('button', { name: /Riprova/ }));
    expect(await screen.findByRole('link', { name: 'PO-2026-000001' })).toBeInTheDocument();
  });
});
