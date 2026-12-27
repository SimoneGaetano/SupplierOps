import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createDelivery, getOrder } from '../../api/endpoints';
import { ORDER_ID, deliveryDetail, orderDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { DeliveryNewPage } from './DeliveryNewPage';

vi.mock('../../api/endpoints', () => ({
  createDelivery: vi.fn(),
  getOrder: vi.fn(),
}));

const getOrderMock = vi.mocked(getOrder);
const createDeliveryMock = vi.mocked(createDelivery);

function renderDeliveryNew() {
  return renderScreen(<DeliveryNewPage />, {
    path: '/orders/:orderId/deliveries/new',
    route: `/orders/${ORDER_ID}/deliveries/new`,
    extraRoutes: [{ path: '/deliveries/:deliveryId', element: <div>Dettaglio consegna</div> }],
  });
}

describe('DeliveryNewPage', () => {
  beforeEach(() => {
    getOrderMock.mockReset();
    createDeliveryMock.mockReset();
  });

  it('mostra le righe con il residuo e invia solo quelle compilate', async () => {
    const user = userEvent.setup();
    getOrderMock.mockResolvedValue(orderDetail({ status: 'APPROVED' }));
    createDeliveryMock.mockResolvedValue(deliveryDetail());
    renderDeliveryNew();

    expect(await screen.findByRole('heading', { name: 'Registra consegna' })).toBeInTheDocument();
    // Riga 1: ordinata 10, ricevuta 0, residuo 10; riga 2: ordinata 100, ricevuta 40, residuo 60.
    expect(screen.getByText('60')).toBeInTheDocument();

    const quantities = screen.getAllByLabelText('Quantità');
    await user.type(quantities[1], '6');
    await user.type(screen.getByLabelText('Nota della consegna (facoltativa)'), 'Parziale');
    await user.click(screen.getByRole('button', { name: 'Registra consegna' }));

    await waitFor(() =>
      expect(createDeliveryMock).toHaveBeenCalledWith(ORDER_ID, {
        lines: [{ purchaseOrderLineId: 'order-line-2', quantity: 6, note: null }],
        note: 'Parziale',
      }),
    );
    expect(await screen.findByText('Dettaglio consegna')).toBeInTheDocument();
  });

  it('una riga già ricevuta interamente non ha campi e non viene inviata', async () => {
    const user = userEvent.setup();
    const order = orderDetail({ status: 'APPROVED' });
    getOrderMock.mockResolvedValue({
      ...order,
      lines: [{ ...order.lines[0], quantityReceived: 10 }, order.lines[1]],
    });
    createDeliveryMock.mockResolvedValue(deliveryDetail());
    renderDeliveryNew();

    expect(await screen.findByText('Già ricevuta interamente')).toBeInTheDocument();
    const quantities = screen.getAllByLabelText('Quantità');
    expect(quantities).toHaveLength(1);
    await user.type(quantities[0], '6');
    await user.click(screen.getByRole('button', { name: 'Registra consegna' }));

    await waitFor(() =>
      expect(createDeliveryMock).toHaveBeenCalledWith(ORDER_ID, {
        lines: [{ purchaseOrderLineId: 'order-line-2', quantity: 6, note: null }],
        note: null,
      }),
    );
  });

  it('senza quantità chiede almeno una riga e non chiama l’API', async () => {
    const user = userEvent.setup();
    getOrderMock.mockResolvedValue(orderDetail({ status: 'APPROVED' }));
    renderDeliveryNew();

    await user.click(await screen.findByRole('button', { name: 'Registra consegna' }));
    expect(
      await screen.findByText('Indica la quantità arrivata per almeno una riga.'),
    ).toBeInTheDocument();
    expect(createDeliveryMock).not.toHaveBeenCalled();

    const quantity = screen.getAllByLabelText('Quantità')[0];
    await user.type(quantity, 'dieci');
    await user.click(screen.getByRole('button', { name: 'Registra consegna' }));
    expect(
      await screen.findByText(
        'Le quantità devono essere numeri maggiori di zero (virgola o punto).',
      ),
    ).toBeInTheDocument();
    expect(createDeliveryMock).not.toHaveBeenCalled();
  });

  it('l’eccedenza rifiutata dal server si mostra col codice quantity_exceeds_ordered', async () => {
    const user = userEvent.setup();
    getOrderMock.mockResolvedValue(orderDetail({ status: 'APPROVED' }));
    createDeliveryMock.mockRejectedValue(
      apiError(409, 'quantity_exceeds_ordered', 'La quantità supera quella ordinata'),
    );
    renderDeliveryNew();

    const quantity = (await screen.findAllByLabelText('Quantità'))[0];
    await user.type(quantity, '99');
    await user.click(screen.getByRole('button', { name: 'Registra consegna' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('quantity_exceeds_ordered');
    expect(alert).toHaveTextContent('La quantità supera quella ordinata');
  });

  it('su un ordine non approvato non c’è il modulo di registrazione', async () => {
    getOrderMock.mockResolvedValue(orderDetail({ status: 'DRAFT' }));
    renderDeliveryNew();

    expect(await screen.findByText('Ordine non approvato')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registra consegna' })).not.toBeInTheDocument();
  });

  it('un errore nel caricamento dell’ordine mostra il codice vero e «Riprova»', async () => {
    getOrderMock.mockRejectedValue(apiError(404, 'not_found', 'Ordine non trovato'));
    renderDeliveryNew();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent("Impossibile caricare l'ordine");
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
