import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  cancelRfq,
  closeRfq,
  createOrder,
  getRfq,
  listRfqOffers,
  sendRfq,
} from '../../api/endpoints';
import { offerSummary, orderDetail, RFQ_ID, rfqDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { RfqDetailPage } from './RfqDetailPage';

vi.mock('../../api/endpoints', () => ({
  cancelRfq: vi.fn(),
  closeRfq: vi.fn(),
  createOrder: vi.fn(),
  getRfq: vi.fn(),
  listRfqOffers: vi.fn(),
  sendRfq: vi.fn(),
}));

const getRfqMock = vi.mocked(getRfq);
const listRfqOffersMock = vi.mocked(listRfqOffers);
const sendRfqMock = vi.mocked(sendRfq);
const closeRfqMock = vi.mocked(closeRfq);
const cancelRfqMock = vi.mocked(cancelRfq);
const createOrderMock = vi.mocked(createOrder);

function renderDetail(roles: string[] = ['BUYER']) {
  return renderScreen(<RfqDetailPage />, {
    path: '/rfqs/:rfqId',
    route: `/rfqs/${RFQ_ID}`,
    roles,
    extraRoutes: [{ path: '/orders/:orderId', element: <div>Dettaglio ordine</div> }],
  });
}

describe('RfqDetailPage', () => {
  beforeEach(() => {
    window.localStorage.clear();
    getRfqMock.mockReset();
    listRfqOffersMock.mockReset();
    sendRfqMock.mockReset();
    closeRfqMock.mockReset();
    cancelRfqMock.mockReset();
    createOrderMock.mockReset();
    listRfqOffersMock.mockResolvedValue([]);
  });

  it('in bozza mostra dati, righe, invitati e le azioni Modifica, Invia, Annulla', async () => {
    getRfqMock.mockResolvedValue(rfqDetail());
    renderDetail();

    expect(await screen.findByText('RFQ-2026-000001')).toBeInTheDocument();
    expect(screen.getByText('Materiale di consumo')).toBeInTheDocument();
    expect(screen.getAllByText('Bozza').length).toBeGreaterThan(0);
    expect(screen.getByRole('link', { name: 'Modifica' })).toHaveAttribute(
      'href',
      `/rfqs/${RFQ_ID}/edit`,
    );
    expect(screen.getByRole('button', { name: 'Invia' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Annulla' })).toBeInTheDocument();
    expect(screen.getByText('Guanti da lavoro')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Forniture Gamma S.r.l.' })).toHaveAttribute(
      'href',
      '/suppliers/supplier-1',
    );
    expect(screen.queryByRole('link', { name: 'Registra offerta' })).not.toBeInTheDocument();
    expect(screen.getByText('Nessuna offerta registrata')).toBeInTheDocument();
  });

  it('VIEWER e ADMIN non vedono pulsanti di scrittura', async () => {
    getRfqMock.mockResolvedValue(rfqDetail());
    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderDetail(roles);
      expect(await screen.findByText('RFQ-2026-000001')).toBeInTheDocument();
      expect(screen.queryByRole('link', { name: 'Modifica' })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Invia' })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Annulla' })).not.toBeInTheDocument();
      view.unmount();
    }
  });

  it('inviata: Registra offerta, Chiudi, Annulla, Confronta offerte e le offerte ricevute', async () => {
    getRfqMock.mockResolvedValue(rfqDetail({ status: 'SENT', sentAt: '2026-12-02T08:00:00Z' }));
    listRfqOffersMock.mockResolvedValue([
      offerSummary({ source: 'INTAKE' }),
      offerSummary({
        id: 'offer-2',
        supplierId: 'supplier-2',
        supplierName: 'Acciai Beta S.p.A.',
        status: 'DRAFT',
        expired: true,
        validUntil: '2026-11-30',
      }),
    ]);
    renderDetail();

    expect(await screen.findByText('RFQ-2026-000001')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Registra offerta' })).toHaveAttribute(
      'href',
      `/rfqs/${RFQ_ID}/offers/new`,
    );
    expect(screen.getByRole('button', { name: 'Chiudi' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Annulla' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Confronta offerte' })).toHaveAttribute(
      'href',
      `/rfqs/${RFQ_ID}/compare`,
    );

    // Il fornitore compare sia fra gli invitati sia fra le offerte ricevute.
    expect((await screen.findAllByText('Forniture Gamma S.r.l.')).length).toBeGreaterThan(0);
    expect(screen.getByText('Da documento')).toBeInTheDocument();
    expect(screen.getByText('Scaduta')).toBeInTheDocument();
    const offerLinks = screen.getAllByRole('link', { name: 'Dettaglio offerta' });
    expect(offerLinks).toHaveLength(2);
    expect(offerLinks[0]).toHaveAttribute('href', '/offers/offer-1');
    expect(offerLinks[1]).toHaveAttribute('href', '/offers/offer-2');
  });

  it('«Chiudi» chiede conferma, chiama l’API e rilegge la richiesta', async () => {
    const user = userEvent.setup();
    getRfqMock
      .mockResolvedValueOnce(rfqDetail({ status: 'SENT' }))
      .mockResolvedValue(rfqDetail({ status: 'CLOSED', closedAt: '2026-12-05T10:00:00Z' }));
    closeRfqMock.mockResolvedValue(rfqDetail({ status: 'CLOSED' }));
    renderDetail();

    await user.click(await screen.findByRole('button', { name: 'Chiudi' }));
    const dialog = screen.getByRole('dialog', { name: 'Chiudere la richiesta di offerta?' });
    await user.click(within(dialog).getByRole('button', { name: 'Chiudi' }));

    await waitFor(() => expect(closeRfqMock).toHaveBeenCalledWith(RFQ_ID));
    expect(await screen.findByText('Chiusa')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('il pulsante di annullamento chiede conferma e non annulla se si rinuncia', async () => {
    const user = userEvent.setup();
    getRfqMock.mockResolvedValue(rfqDetail());
    renderDetail();

    await user.click(await screen.findByRole('button', { name: 'Annulla' }));
    const dialog = screen.getByRole('dialog', { name: 'Annullare la richiesta di offerta?' });
    await user.click(within(dialog).getByRole('button', { name: 'Non annullare' }));

    expect(cancelRfqMock).not.toHaveBeenCalled();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('un conflitto di versione su «Invia» mostra il riquadro con «Ricarica dati»', async () => {
    const user = userEvent.setup();
    getRfqMock.mockResolvedValue(rfqDetail());
    sendRfqMock.mockRejectedValue(
      apiError(409, 'version_conflict', 'La richiesta è stata modificata da un altro utente'),
    );
    renderDetail();

    await user.click(await screen.findByRole('button', { name: 'Invia' }));
    const dialog = screen.getByRole('dialog', { name: 'Inviare la richiesta di offerta?' });
    await user.click(within(dialog).getByRole('button', { name: 'Invia' }));

    expect(await screen.findByText('Dati modificati da un altro utente')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Ricarica dati/ })).toBeInTheDocument();
  });

  it('aggiudicata con offerta selezionata: «Crea ordine» porta al dettaglio e ricorda il collegamento', async () => {
    const user = userEvent.setup();
    getRfqMock.mockResolvedValue(
      rfqDetail({ status: 'AWARDED', awardedAt: '2026-12-04T10:00:00Z' }),
    );
    listRfqOffersMock.mockResolvedValue([offerSummary({ status: 'SELECTED' })]);
    createOrderMock.mockResolvedValue(orderDetail());
    const view = renderDetail();

    expect(
      await screen.findByText('Offerta selezionata: Forniture Gamma S.r.l.'),
    ).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Registra offerta' })).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Crea ordine' }));
    await waitFor(() => expect(createOrderMock).toHaveBeenCalledWith('offer-1'));
    expect(await screen.findByText('Dettaglio ordine')).toBeInTheDocument();
    view.unmount();

    window.localStorage.setItem(
      'so-order-links',
      JSON.stringify({ 'offer-1': { id: 'order-1', number: 'PO-2026-000001' } }),
    );
    renderDetail();
    expect(await screen.findByRole('link', { name: 'Apri ordine PO-2026-000001' })).toHaveAttribute(
      'href',
      '/orders/order-1',
    );
  });

  it('un errore nel caricamento mostra il codice vero e «Riprova»', async () => {
    getRfqMock.mockRejectedValue(apiError(404, 'not_found', 'Richiesta di offerta non trovata'));
    renderDetail();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Impossibile caricare la richiesta di offerta');
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
