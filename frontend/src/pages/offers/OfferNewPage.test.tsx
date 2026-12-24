import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createOffer, getRfq, listRfqOffers, replaceOfferLines } from '../../api/endpoints';
import { offerDetail, offerSummary, RFQ_ID, rfqDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { OfferNewPage } from './OfferNewPage';

vi.mock('../../api/endpoints', () => ({
  createOffer: vi.fn(),
  getRfq: vi.fn(),
  listRfqOffers: vi.fn(),
  replaceOfferLines: vi.fn(),
}));

const getRfqMock = vi.mocked(getRfq);
const listRfqOffersMock = vi.mocked(listRfqOffers);
const createOfferMock = vi.mocked(createOffer);
const replaceOfferLinesMock = vi.mocked(replaceOfferLines);

function renderNewOffer(roles: string[] = ['BUYER']) {
  return renderScreen(<OfferNewPage />, {
    path: '/rfqs/:rfqId/offers/new',
    route: `/rfqs/${RFQ_ID}/offers/new`,
    roles,
    extraRoutes: [{ path: '/offers/:offerId', element: <div>Dettaglio offerta</div> }],
  });
}

describe('OfferNewPage', () => {
  beforeEach(() => {
    window.localStorage.clear();
    getRfqMock.mockReset();
    listRfqOffersMock.mockReset();
    createOfferMock.mockReset();
    replaceOfferLinesMock.mockReset();
    getRfqMock.mockResolvedValue(
      rfqDetail({
        status: 'SENT',
        suppliers: [
          {
            supplierId: 'supplier-1',
            supplierName: 'Forniture Gamma S.r.l.',
            active: true,
            invitedAt: '2026-12-01T09:00:00Z',
          },
          {
            supplierId: 'supplier-2',
            supplierName: 'Acciai Beta S.p.A.',
            active: false,
            invitedAt: '2026-12-01T09:00:00Z',
          },
        ],
      }),
    );
    listRfqOffersMock.mockResolvedValue([]);
  });

  it('registra testata e una riga per ogni riga della richiesta, poi apre il dettaglio', async () => {
    const user = userEvent.setup();
    createOfferMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    replaceOfferLinesMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    renderNewOffer();

    await user.selectOptions(await screen.findByLabelText('Fornitore'), 'supplier-1');
    expect(screen.getByLabelText('Valuta')).toHaveValue('EUR');
    fireEvent.change(screen.getByLabelText("Validità dell'offerta"), {
      target: { value: '2026-12-31' },
    });
    await user.type(screen.getAllByLabelText('Nota (facoltativa)')[0], 'Nota offerta');

    const row1 = screen.getByRole('group', { name: 'Riga 1' });
    const row2 = screen.getByRole('group', { name: 'Riga 2' });
    await user.type(within(row1).getByLabelText('Prezzo unitario'), '25,50');
    await user.type(within(row1).getByLabelText('Giorni di consegna'), '5');
    await user.type(within(row2).getByLabelText('Prezzo unitario'), '10.005');
    await user.type(within(row2).getByLabelText('Giorni di consegna'), '7');
    await user.type(within(row2).getByLabelText('Nota (facoltativa)'), 'Nota riga');

    await user.click(screen.getByRole('button', { name: 'Registra offerta' }));

    await waitFor(() =>
      expect(createOfferMock).toHaveBeenCalledWith(RFQ_ID, {
        supplierId: 'supplier-1',
        currency: 'EUR',
        validUntil: '2026-12-31',
        note: 'Nota offerta',
      }),
    );
    await waitFor(() =>
      expect(replaceOfferLinesMock).toHaveBeenCalledWith('offer-1', [
        { rfqLineId: 'rfq-line-1', unitPrice: 25.5, leadTimeDays: 5, note: null },
        { rfqLineId: 'rfq-line-2', unitPrice: 10.005, leadTimeDays: 7, note: 'Nota riga' },
      ]),
    );
    expect(await screen.findByText('Dettaglio offerta')).toBeInTheDocument();
  });

  it('il fornitore non attivo è disabilitato; se tutti hanno già un’offerta lo dice', async () => {
    listRfqOffersMock.mockResolvedValue([
      offerSummary(),
      offerSummary({ id: 'offer-2', supplierId: 'supplier-2', supplierName: 'Acciai Beta S.p.A.' }),
    ]);
    renderNewOffer();

    expect(await screen.findByText('Nessun fornitore disponibile')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registra offerta' })).not.toBeInTheDocument();
  });

  it('non invia nulla se mancano fornitore, prezzo o giorni di consegna', async () => {
    const user = userEvent.setup();
    renderNewOffer();

    await user.click(await screen.findByRole('button', { name: 'Registra offerta' }));

    expect(await screen.findByText('Il fornitore è obbligatorio')).toBeInTheDocument();
    expect(screen.getAllByText('Il prezzo unitario è obbligatorio')).toHaveLength(2);
    expect(screen.getAllByText('I giorni di consegna sono obbligatori')).toHaveLength(2);
    expect(createOfferMock).not.toHaveBeenCalled();
  });

  it('su una richiesta non inviata non si registrano offerte', async () => {
    getRfqMock.mockResolvedValue(rfqDetail({ status: 'DRAFT' }));
    renderNewOffer();

    expect(await screen.findByText('La richiesta non accetta nuove offerte')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registra offerta' })).not.toBeInTheDocument();
  });

  it('gli errori del server sulle righe vanno sotto i campi corrispondenti', async () => {
    const user = userEvent.setup();
    createOfferMock.mockRejectedValue(
      apiError(400, 'validation_failed', 'Validazione non riuscita', [
        { field: 'lines[1].unitPrice', message: 'Prezzo rifiutato dal server' },
        { field: 'lines[0].leadTimeDays', message: 'Tempi rifiutati dal server' },
      ]),
    );
    renderNewOffer();

    await user.selectOptions(await screen.findByLabelText('Fornitore'), 'supplier-1');
    const row1 = screen.getByRole('group', { name: 'Riga 1' });
    const row2 = screen.getByRole('group', { name: 'Riga 2' });
    await user.type(within(row1).getByLabelText('Prezzo unitario'), '25');
    await user.type(within(row1).getByLabelText('Giorni di consegna'), '5');
    await user.type(within(row2).getByLabelText('Prezzo unitario'), '10');
    await user.type(within(row2).getByLabelText('Giorni di consegna'), '7');
    await user.click(screen.getByRole('button', { name: 'Registra offerta' }));

    expect(await screen.findByText('Prezzo rifiutato dal server')).toBeInTheDocument();
    expect(screen.getByText('Tempi rifiutati dal server')).toBeInTheDocument();
    expect(within(row2).getByLabelText('Prezzo unitario')).toHaveAttribute('aria-invalid', 'true');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(replaceOfferLinesMock).not.toHaveBeenCalled();
  });

  it('se la bozza si crea ma le righe non si salvano, mostra l’errore e il link alla bozza', async () => {
    const user = userEvent.setup();
    createOfferMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    replaceOfferLinesMock.mockRejectedValue(
      apiError(400, 'validation_failed', 'Righe non valide', [
        { field: 'lines[0].unitPrice', message: 'Prezzo rifiutato' },
      ]),
    );
    renderNewOffer();

    await user.selectOptions(await screen.findByLabelText('Fornitore'), 'supplier-1');
    const row1 = screen.getByRole('group', { name: 'Riga 1' });
    const row2 = screen.getByRole('group', { name: 'Riga 2' });
    await user.type(within(row1).getByLabelText('Prezzo unitario'), '25');
    await user.type(within(row1).getByLabelText('Giorni di consegna'), '5');
    await user.type(within(row2).getByLabelText('Prezzo unitario'), '10');
    await user.type(within(row2).getByLabelText('Giorni di consegna'), '7');
    await user.click(screen.getByRole('button', { name: 'Registra offerta' }));

    expect(await screen.findByText('Bozza creata, righe non salvate')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Apri la bozza creata' })).toHaveAttribute(
      'href',
      '/offers/offer-1',
    );
    expect(screen.queryByText('Dettaglio offerta')).not.toBeInTheDocument();
  });
});
