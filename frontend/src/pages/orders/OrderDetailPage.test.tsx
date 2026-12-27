import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  approveOrder,
  cancelOrder,
  createIncident,
  getOrder,
  listOrderDeliveries,
  listOrderIncidents,
  rejectOrder,
  submitOrder,
} from '../../api/endpoints';
import {
  DELIVERY_ID,
  INCIDENT_ID,
  ORDER_ID,
  deliverySummary,
  incidentDetail,
  incidentSummary,
  orderDetail,
} from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { OrderDetailPage } from './OrderDetailPage';

vi.mock('../../api/endpoints', () => ({
  approveOrder: vi.fn(),
  cancelOrder: vi.fn(),
  createIncident: vi.fn(),
  getOrder: vi.fn(),
  listOrderDeliveries: vi.fn(),
  listOrderIncidents: vi.fn(),
  rejectOrder: vi.fn(),
  submitOrder: vi.fn(),
}));

const getOrderMock = vi.mocked(getOrder);
const submitOrderMock = vi.mocked(submitOrder);
const approveOrderMock = vi.mocked(approveOrder);
const rejectOrderMock = vi.mocked(rejectOrder);
const cancelOrderMock = vi.mocked(cancelOrder);
const listOrderDeliveriesMock = vi.mocked(listOrderDeliveries);
const listOrderIncidentsMock = vi.mocked(listOrderIncidents);
const createIncidentMock = vi.mocked(createIncident);

function renderOrder(roles: string[] = ['BUYER'], withIncidentRoute = false) {
  return renderScreen(<OrderDetailPage />, {
    path: '/orders/:orderId',
    route: `/orders/${ORDER_ID}`,
    roles,
    extraRoutes: withIncidentRoute
      ? [{ path: '/incidents/:incidentId', element: <div>Dettaglio incidente</div> }]
      : [],
  });
}

describe('OrderDetailPage', () => {
  beforeEach(() => {
    getOrderMock.mockReset();
    submitOrderMock.mockReset();
    approveOrderMock.mockReset();
    rejectOrderMock.mockReset();
    cancelOrderMock.mockReset();
    listOrderDeliveriesMock.mockReset();
    listOrderIncidentsMock.mockReset();
    createIncidentMock.mockReset();
    listOrderDeliveriesMock.mockResolvedValue([]);
    listOrderIncidentsMock.mockResolvedValue([]);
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

  it('mostra le consegne e gli incidenti dell’ordine con i collegamenti al dettaglio', async () => {
    getOrderMock.mockResolvedValue(
      orderDetail({ status: 'APPROVED', fulfillmentStatus: 'PARTIALLY_RECEIVED' }),
    );
    listOrderDeliveriesMock.mockResolvedValue([deliverySummary()]);
    listOrderIncidentsMock.mockResolvedValue([incidentSummary()]);
    renderOrder();

    expect(await screen.findByText('Consegna parziale')).toBeInTheDocument();
    expect(screen.getByText('Ritardo nella consegna dei guanti')).toBeInTheDocument();
    const hrefs = (await screen.findAllByRole('link', { name: 'Dettaglio' })).map((link) =>
      link.getAttribute('href'),
    );
    expect(hrefs).toContain(`/deliveries/${DELIVERY_ID}`);
    expect(hrefs).toContain(`/incidents/${INCIDENT_ID}`);
  });

  it('«Registra consegna» solo su ordine approvato e per chi scrive; «Apri incidente» mai a VIEWER', async () => {
    getOrderMock.mockResolvedValueOnce(orderDetail({ status: 'DRAFT' }));
    const draftView = renderOrder(['BUYER']);
    expect(await screen.findByText('Bozza')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Registra consegna' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Apri incidente' })).toBeInTheDocument();
    draftView.unmount();

    getOrderMock.mockResolvedValue(
      orderDetail({ status: 'APPROVED', fulfillmentStatus: 'NOT_STARTED' }),
    );
    const approvedView = renderOrder(['BUYER']);
    expect(await screen.findByRole('link', { name: 'Registra consegna' })).toHaveAttribute(
      'href',
      `/orders/${ORDER_ID}/deliveries/new`,
    );
    approvedView.unmount();

    renderOrder(['VIEWER']);
    expect(await screen.findByText('Approvato')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Registra consegna' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Apri incidente' })).not.toBeInTheDocument();
  });

  it('«Apri incidente» richiede la descrizione, invia tipo e consegna e apre il dettaglio', async () => {
    const user = userEvent.setup();
    getOrderMock.mockResolvedValue(orderDetail({ status: 'APPROVED' }));
    listOrderDeliveriesMock.mockResolvedValue([deliverySummary()]);
    createIncidentMock.mockResolvedValue(incidentDetail());
    renderOrder(['BUYER'], true);

    await user.click(await screen.findByRole('button', { name: 'Apri incidente' }));
    await user.click(screen.getByRole('button', { name: 'Conferma apertura' }));
    expect(
      await screen.findByText("La descrizione dell'incidente è obbligatoria"),
    ).toBeInTheDocument();
    expect(createIncidentMock).not.toHaveBeenCalled();

    const deliverySelect = screen.getByLabelText('Consegna contestata (facoltativa)');
    await waitFor(() => expect(deliverySelect.querySelectorAll('option')).toHaveLength(2));
    await user.selectOptions(screen.getByLabelText('Tipo di incidente'), 'DAMAGED_GOODS');
    await user.selectOptions(deliverySelect, DELIVERY_ID);
    await user.type(screen.getByLabelText('Descrizione'), 'Collo ammaccato');
    await user.click(screen.getByRole('button', { name: 'Conferma apertura' }));

    await waitFor(() =>
      expect(createIncidentMock).toHaveBeenCalledWith(ORDER_ID, {
        type: 'DAMAGED_GOODS',
        description: 'Collo ammaccato',
        deliveryId: DELIVERY_ID,
        deliveryLineId: null,
      }),
    );
    expect(await screen.findByText('Dettaglio incidente')).toBeInTheDocument();
  });
});
