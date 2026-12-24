import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createOrder, getOffer, submitOffer, withdrawOffer } from '../../api/endpoints';
import { OFFER_ID, offerDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { OfferDetailPage } from './OfferDetailPage';

vi.mock('../../api/endpoints', () => ({
  createOrder: vi.fn(),
  getOffer: vi.fn(),
  submitOffer: vi.fn(),
  withdrawOffer: vi.fn(),
}));

const getOfferMock = vi.mocked(getOffer);
const submitOfferMock = vi.mocked(submitOffer);
const withdrawOfferMock = vi.mocked(withdrawOffer);
const createOrderMock = vi.mocked(createOrder);

function renderOffer(roles: string[] = ['BUYER']) {
  return renderScreen(<OfferDetailPage />, {
    path: '/offers/:offerId',
    route: `/offers/${OFFER_ID}`,
    roles,
    extraRoutes: [{ path: '/orders/:orderId', element: <div>Dettaglio ordine</div> }],
  });
}

describe('OfferDetailPage', () => {
  beforeEach(() => {
    window.localStorage.clear();
    getOfferMock.mockReset();
    submitOfferMock.mockReset();
    withdrawOfferMock.mockReset();
    createOrderMock.mockReset();
  });

  it('in bozza mostra totale, validità, righe e le azioni Modifica righe, Presenta, Ritira', async () => {
    getOfferMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    renderOffer();

    expect(
      await screen.findByRole('heading', { name: 'Forniture Gamma S.r.l.' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Bozza')).toBeInTheDocument();
    expect(screen.getByText('Guanti da lavoro')).toBeInTheDocument();
    // Quantità, prezzo unitario, totale riga e tempi.
    expect(screen.getByText('100')).toBeInTheDocument();
    expect(screen.getAllByText('5 gg').length).toBeGreaterThan(0);
    expect(screen.getByText('Consegna franco destino')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Modifica righe' })).toHaveAttribute(
      'href',
      `/offers/${OFFER_ID}/edit`,
    );
    expect(screen.getByRole('button', { name: 'Presenta' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Ritira' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Richiesta RFQ-2026-000001' })).toHaveAttribute(
      'href',
      '/rfqs/rfq-1',
    );
  });

  it('presentata è in sola lettura: nessuna azione e nessun pulsante di modifica', async () => {
    getOfferMock.mockResolvedValue(offerDetail({ status: 'SUBMITTED' }));
    renderOffer();

    expect(await screen.findByText('Presentata')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Modifica righe' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Presenta' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Ritira' })).not.toBeInTheDocument();
  });

  it('VIEWER e ADMIN non vedono pulsanti di scrittura', async () => {
    getOfferMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderOffer(roles);
      expect(
        await screen.findByRole('heading', { name: 'Forniture Gamma S.r.l.' }),
      ).toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Presenta' })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Ritira' })).not.toBeInTheDocument();
      expect(screen.queryByRole('link', { name: 'Modifica righe' })).not.toBeInTheDocument();
      view.unmount();
    }
  });

  it('selezionata: badge, fonte INTAKE con riferimento, scaduta e collegamento all’ordine', async () => {
    window.localStorage.setItem(
      'so-order-links',
      JSON.stringify({ 'offer-1': { id: 'order-1', number: 'PO-2026-000001' } }),
    );
    getOfferMock.mockResolvedValue(
      offerDetail({
        status: 'SELECTED',
        source: 'INTAKE',
        intakeReference: 'impronta-sha256-abc',
        expired: true,
      }),
    );
    renderOffer();

    expect(await screen.findByText('Selezionata')).toBeInTheDocument();
    expect(screen.getAllByText('Da documento').length).toBeGreaterThan(0);
    expect(screen.getByText(/impronta-sha256-abc/)).toBeInTheDocument();
    expect(screen.getByText('Scaduta')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Apri ordine PO-2026-000001' })).toHaveAttribute(
      'href',
      '/orders/order-1',
    );
  });

  it('«Presenta» chiede conferma, chiama l’API e rilegge l’offerta', async () => {
    const user = userEvent.setup();
    getOfferMock
      .mockResolvedValueOnce(offerDetail({ status: 'DRAFT' }))
      .mockResolvedValue(offerDetail({ status: 'SUBMITTED' }));
    submitOfferMock.mockResolvedValue(offerDetail({ status: 'SUBMITTED' }));
    renderOffer();

    await user.click(await screen.findByRole('button', { name: 'Presenta' }));
    const dialog = screen.getByRole('dialog', { name: "Presentare l'offerta?" });
    await user.click(within(dialog).getByRole('button', { name: 'Presenta' }));

    await waitFor(() => expect(submitOfferMock).toHaveBeenCalledWith(OFFER_ID));
    expect(await screen.findByText('Presentata')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Presenta' })).not.toBeInTheDocument();
  });

  it('«Ritira» chiede conferma, chiama l’API e rilegge l’offerta', async () => {
    const user = userEvent.setup();
    getOfferMock
      .mockResolvedValueOnce(offerDetail({ status: 'DRAFT' }))
      .mockResolvedValue(offerDetail({ status: 'WITHDRAWN' }));
    withdrawOfferMock.mockResolvedValue(offerDetail({ status: 'WITHDRAWN' }));
    renderOffer();

    await user.click(await screen.findByRole('button', { name: 'Ritira' }));
    const dialog = screen.getByRole('dialog', { name: "Ritirare l'offerta?" });
    await user.click(within(dialog).getByRole('button', { name: 'Ritira offerta' }));

    await waitFor(() => expect(withdrawOfferMock).toHaveBeenCalledWith(OFFER_ID));
    expect(await screen.findByText('Ritirata')).toBeInTheDocument();
  });

  it('su un conflitto di versione mostra il riquadro con «Ricarica dati»', async () => {
    const user = userEvent.setup();
    getOfferMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    submitOfferMock.mockRejectedValue(
      apiError(409, 'version_conflict', 'Offerta modificata nel frattempo'),
    );
    renderOffer();

    await user.click(await screen.findByRole('button', { name: 'Presenta' }));
    const dialog = screen.getByRole('dialog', { name: "Presentare l'offerta?" });
    await user.click(within(dialog).getByRole('button', { name: 'Presenta' }));

    expect(await screen.findByText('Dati modificati da un altro utente')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Ricarica dati/ })).toBeInTheDocument();
  });

  it('selezionata senza collegamento ricordato: «Crea ordine» invia l’offerta e apre il dettaglio', async () => {
    const user = userEvent.setup();
    getOfferMock.mockResolvedValue(
      offerDetail({ status: 'SELECTED', selectedAt: '2026-12-04T10:00:00Z' }),
    );
    createOrderMock.mockResolvedValue({
      id: 'order-1',
      number: 'PO-2026-000001',
    } as never);
    renderOffer();

    await user.click(await screen.findByRole('button', { name: 'Crea ordine' }));
    await waitFor(() => expect(createOrderMock).toHaveBeenCalledWith(OFFER_ID));
    expect(await screen.findByText('Dettaglio ordine')).toBeInTheDocument();
  });

  it('un errore nel caricamento mostra il codice vero e «Riprova»', async () => {
    getOfferMock.mockRejectedValue(apiError(404, 'not_found', 'Offerta non trovata'));
    renderOffer();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
