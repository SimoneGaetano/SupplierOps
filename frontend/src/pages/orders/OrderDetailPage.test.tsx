import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { approveOrder, cancelOrder, getOrder, rejectOrder, submitOrder } from '../../api/endpoints';
import { ORDER_ID, orderDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { OrderDetailPage } from './OrderDetailPage';

vi.mock('../../api/endpoints', () => ({
  approveOrder: vi.fn(),
  cancelOrder: vi.fn(),
  getOrder: vi.fn(),
  rejectOrder: vi.fn(),
  submitOrder: vi.fn(),
}));

const getOrderMock = vi.mocked(getOrder);
const submitOrderMock = vi.mocked(submitOrder);
const approveOrderMock = vi.mocked(approveOrder);
const rejectOrderMock = vi.mocked(rejectOrder);
const cancelOrderMock = vi.mocked(cancelOrder);

function renderOrder(roles: string[] = ['BUYER']) {
  return renderScreen(<OrderDetailPage />, {
    path: '/orders/:orderId',
    route: `/orders/${ORDER_ID}`,
    roles,
  });
}

describe('OrderDetailPage', () => {
  beforeEach(() => {
    getOrderMock.mockReset();
    submitOrderMock.mockReset();
    approveOrderMock.mockReset();
    rejectOrderMock.mockReset();
    cancelOrderMock.mockReset();
  });

  it('in bozza mostra snapshot, totali, riferimenti e «Invia in approvazione»', async () => {
    getOrderMock.mockResolvedValue(orderDetail());
    renderOrder();

    expect(await screen.findByText('PO-2026-000001')).toBeInTheDocument();
    expect(screen.getAllByText('Bozza').length).toBeGreaterThan(0);
    expect(screen.getByText('Non consegnato')).toBeInTheDocument();
    expect(screen.getByText('Guanti da lavoro')).toBeInTheDocument();
    expect(screen.getByText('Rondelle M8')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Richiesta RFQ-2026-000001' })).toHaveAttribute(
      'href',
      '/rfqs/rfq-1',
    );
    expect(screen.getByRole('link', { name: 'Offerta selezionata' })).toHaveAttribute(
      'href',
      '/offers/offer-1',
    );
    expect(screen.getByRole('button', { name: 'Invia in approvazione' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Annulla ordine' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Approva' })).not.toBeInTheDocument();
  });

  it('VIEWER e ADMIN non vedono pulsanti di scrittura', async () => {
    getOrderMock.mockResolvedValue(orderDetail({ status: 'PENDING_APPROVAL' }));
    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderOrder(roles);
      expect(await screen.findByText('PO-2026-000001')).toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Approva' })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Rifiuta' })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Annulla ordine' })).not.toBeInTheDocument();
      view.unmount();
    }
  });

  it('in attesa di approvazione: «Approva» e «Rifiuta» solo per PROCUREMENT_MANAGER', async () => {
    getOrderMock.mockResolvedValue(orderDetail({ status: 'PENDING_APPROVAL' }));
    const buyerView = renderOrder(['BUYER']);
    expect(await screen.findByText('In approvazione')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Approva' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Rifiuta' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Annulla ordine' })).toBeInTheDocument();
    buyerView.unmount();

    renderOrder(['PROCUREMENT_MANAGER']);
    expect(await screen.findByRole('button', { name: 'Approva' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Rifiuta' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Annulla ordine' })).toBeInTheDocument();
  });

  it('«Approva» chiede conferma, chiama l’API e mostra lo stato aggiornato', async () => {
    const user = userEvent.setup();
    getOrderMock
      .mockResolvedValueOnce(orderDetail({ status: 'PENDING_APPROVAL' }))
      .mockResolvedValue(orderDetail({ status: 'APPROVED', approvedAt: '2026-12-04T10:00:00Z' }));
    approveOrderMock.mockResolvedValue(orderDetail({ status: 'APPROVED' }));
    renderOrder(['PROCUREMENT_MANAGER']);

    await user.click(await screen.findByRole('button', { name: 'Approva' }));
    const dialog = screen.getByRole('dialog', { name: "Approvare l'ordine?" });
    await user.click(within(dialog).getByRole('button', { name: 'Approva' }));

    await waitFor(() => expect(approveOrderMock).toHaveBeenCalledWith(ORDER_ID));
    expect(await screen.findByText('Approvato')).toBeInTheDocument();
  });

  it('l’auto-approvazione rifiutata dal server si mostra col codice vero', async () => {
    const user = userEvent.setup();
    getOrderMock.mockResolvedValue(orderDetail({ status: 'PENDING_APPROVAL' }));
    approveOrderMock.mockRejectedValue(
      apiError(409, 'self_approval_forbidden', 'Chi ha creato l’ordine non può approvarlo'),
    );
    renderOrder(['PROCUREMENT_MANAGER']);

    await user.click(await screen.findByRole('button', { name: 'Approva' }));
    const dialog = screen.getByRole('dialog', { name: "Approvare l'ordine?" });
    await user.click(within(dialog).getByRole('button', { name: 'Approva' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('self_approval_forbidden');
    expect(alert).toHaveTextContent('Chi ha creato l’ordine non può approvarlo');
  });

  it('«Rifiuta» richiede la motivazione e poi invia il rifiuto', async () => {
    const user = userEvent.setup();
    getOrderMock
      .mockResolvedValueOnce(orderDetail({ status: 'PENDING_APPROVAL' }))
      .mockResolvedValue(
        orderDetail({
          status: 'REJECTED',
          rejectionReason: 'Prezzi oltre budget',
        }),
      );
    rejectOrderMock.mockResolvedValue(orderDetail({ status: 'REJECTED' }));
    renderOrder(['PROCUREMENT_MANAGER']);

    await user.click(await screen.findByRole('button', { name: 'Rifiuta' }));
    await user.click(screen.getByRole('button', { name: 'Conferma rifiuto' }));
    expect(
      await screen.findByText('La motivazione del rifiuto è obbligatoria'),
    ).toBeInTheDocument();
    expect(rejectOrderMock).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText('Motivazione del rifiuto'), 'Prezzi oltre budget');
    await user.click(screen.getByRole('button', { name: 'Conferma rifiuto' }));

    await waitFor(() =>
      expect(rejectOrderMock).toHaveBeenCalledWith(ORDER_ID, 'Prezzi oltre budget'),
    );
    expect((await screen.findAllByText('Rifiutato')).length).toBeGreaterThan(0);
  });

  it('«Invia in approvazione» passa dallo stato Bozza a In approvazione', async () => {
    const user = userEvent.setup();
    getOrderMock
      .mockResolvedValueOnce(orderDetail({ status: 'DRAFT' }))
      .mockResolvedValue(orderDetail({ status: 'PENDING_APPROVAL' }));
    submitOrderMock.mockResolvedValue(orderDetail({ status: 'PENDING_APPROVAL' }));
    renderOrder();

    await user.click(await screen.findByRole('button', { name: 'Invia in approvazione' }));
    const dialog = screen.getByRole('dialog', { name: "Inviare l'ordine in approvazione?" });
    await user.click(within(dialog).getByRole('button', { name: 'Invia in approvazione' }));

    await waitFor(() => expect(submitOrderMock).toHaveBeenCalledWith(ORDER_ID));
    expect(await screen.findByText('In approvazione')).toBeInTheDocument();
  });

  it('annullare un ordine con consegne mostra il codice order_has_deliveries', async () => {
    const user = userEvent.setup();
    getOrderMock.mockResolvedValue(
      orderDetail({ status: 'APPROVED', fulfillmentStatus: 'PARTIALLY_RECEIVED' }),
    );
    cancelOrderMock.mockRejectedValue(
      apiError(409, 'order_has_deliveries', "L'ordine ha consegne registrate"),
    );
    renderOrder();

    await user.click(await screen.findByRole('button', { name: 'Annulla ordine' }));
    const dialog = screen.getByRole('dialog', { name: "Annullare l'ordine?" });
    await user.click(within(dialog).getByRole('button', { name: 'Annulla ordine' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('order_has_deliveries');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('un errore nel caricamento mostra il codice vero e «Riprova»', async () => {
    getOrderMock.mockRejectedValue(apiError(404, 'not_found', 'Ordine non trovato'));
    renderOrder();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent("Impossibile caricare l'ordine");
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
