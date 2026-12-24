import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getOfferComparison, getRfq, selectOffer } from '../../api/endpoints';
import type { OfferComparisonResponse } from '../../api/types';
import { RFQ_ID, rfqDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { RfqComparePage } from './RfqComparePage';

vi.mock('../../api/endpoints', () => ({
  createOrder: vi.fn(),
  getOfferComparison: vi.fn(),
  getRfq: vi.fn(),
  selectOffer: vi.fn(),
}));

const getRfqMock = vi.mocked(getRfq);
const getComparisonMock = vi.mocked(getOfferComparison);
const selectOfferMock = vi.mocked(selectOffer);

function comparison(overrides: Partial<OfferComparisonResponse> = {}): OfferComparisonResponse {
  return {
    rfqId: RFQ_ID,
    rfqNumber: 'RFQ-2026-000001',
    currency: 'EUR',
    lines: [
      {
        rfqLineId: 'rfq-line-1',
        productId: 'product-1',
        sku: 'DEMO-001',
        productName: 'Guanti da lavoro',
        unitOfMeasure: 'PACK',
        quantity: 10,
        quotes: [
          { offerId: 'offer-1', unitPrice: 25, lineTotal: 250, leadTimeDays: 5, note: null },
          {
            offerId: 'offer-2',
            unitPrice: 22,
            lineTotal: 220,
            leadTimeDays: 9,
            note: 'Merce a magazzino',
          },
        ],
      },
    ],
    offers: [
      {
        offerId: 'offer-1',
        supplierId: 'supplier-1',
        supplierName: 'Alfa Forniture S.r.l.',
        status: 'SUBMITTED',
        total: 250,
        currency: 'EUR',
        validUntil: '2026-12-31',
        expired: false,
      },
      {
        offerId: 'offer-2',
        supplierId: 'supplier-2',
        supplierName: 'Beta Acciai S.p.A.',
        status: 'SUBMITTED',
        total: 220,
        currency: 'EUR',
        validUntil: '2026-11-30',
        expired: true,
      },
      {
        offerId: 'offer-3',
        supplierId: 'supplier-3',
        supplierName: 'Gamma Plast S.r.l.',
        status: 'REJECTED',
        total: 300,
        currency: 'EUR',
        validUntil: '2026-12-31',
        expired: false,
      },
    ],
    ...overrides,
  };
}

function renderCompare(roles: string[] = ['BUYER']) {
  return renderScreen(<RfqComparePage />, {
    path: '/rfqs/:rfqId/compare',
    route: `/rfqs/${RFQ_ID}/compare`,
    roles,
  });
}

describe('RfqComparePage', () => {
  beforeEach(() => {
    window.localStorage.clear();
    getRfqMock.mockReset();
    getComparisonMock.mockReset();
    selectOfferMock.mockReset();
    getRfqMock.mockResolvedValue(rfqDetail({ status: 'SENT' }));
  });

  it('mostra la matrice righe × offerte con prezzi, tempi, totali e scadenza', async () => {
    getComparisonMock.mockResolvedValue(comparison());
    renderCompare();

    expect(await screen.findByText('Confronto offerte')).toBeInTheDocument();
    expect(screen.getByText('Alfa Forniture S.r.l.')).toBeInTheDocument();
    expect(screen.getByText('Beta Acciai S.p.A.')).toBeInTheDocument();
    expect(screen.getByText('Gamma Plast S.r.l.')).toBeInTheDocument();
    expect(screen.getByText('Guanti da lavoro')).toBeInTheDocument();
    expect(screen.getByText('10 PACK')).toBeInTheDocument();
    expect(screen.getAllByText(/25,00\s?€/).length).toBeGreaterThan(0);
    expect(screen.getByText('5 gg di consegna')).toBeInTheDocument();
    expect(screen.getByText('Merce a magazzino')).toBeInTheDocument();
    // Solo l'offerta presentata e non scaduta offre l'azione di selezione.
    expect(screen.getByText('Scaduta')).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: 'Seleziona' })).toHaveLength(1);
  });

  it('VIEWER non vede «Seleziona»', async () => {
    getComparisonMock.mockResolvedValue(comparison());
    renderCompare(['VIEWER']);

    expect(await screen.findByText('Confronto offerte')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Seleziona' })).not.toBeInTheDocument();
  });

  it('la selezione chiede conferma, invia l’offerta scelta e aggiorna la richiesta', async () => {
    const user = userEvent.setup();
    getComparisonMock.mockResolvedValueOnce(comparison()).mockResolvedValue(
      comparison({
        offers: [
          {
            offerId: 'offer-1',
            supplierId: 'supplier-1',
            supplierName: 'Alfa Forniture S.r.l.',
            status: 'SELECTED',
            total: 250,
            currency: 'EUR',
            validUntil: '2026-12-31',
            expired: false,
          },
        ],
      }),
    );
    getRfqMock
      .mockResolvedValueOnce(rfqDetail({ status: 'SENT' }))
      .mockResolvedValue(rfqDetail({ status: 'AWARDED' }));
    selectOfferMock.mockResolvedValue(rfqDetail({ status: 'AWARDED' }));
    renderCompare();

    await user.click(await screen.findByRole('button', { name: 'Seleziona' }));
    const dialog = screen.getByRole('dialog', {
      name: "Selezionare l'offerta di Alfa Forniture S.r.l.?",
    });
    await user.click(within(dialog).getByRole('button', { name: 'Seleziona offerta' }));

    await waitFor(() => expect(selectOfferMock).toHaveBeenCalledWith(RFQ_ID, 'offer-1'));
    expect(
      await screen.findByText('Richiesta aggiudicata a Alfa Forniture S.r.l.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Crea ordine' })).toBeInTheDocument();
  });

  it('con nessuna offerta presentata mostra lo stato vuoto', async () => {
    getComparisonMock.mockResolvedValue(comparison({ lines: [], offers: [] }));
    renderCompare();

    expect(await screen.findByText('Nessuna offerta da confrontare')).toBeInTheDocument();
  });

  it('un errore del confronto si mostra col codice vero e «Riprova»', async () => {
    getComparisonMock.mockRejectedValue(apiError(404, 'not_found', 'Richiesta non trovata'));
    renderCompare();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
