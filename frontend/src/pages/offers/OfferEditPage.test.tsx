import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getOffer, getRfq, replaceOfferLines, updateOffer } from '../../api/endpoints';
import { OFFER_ID, offerDetail, rfqDetail } from '../../test/fixtures';
import { renderScreen } from '../../test/helpers';
import { OfferEditPage } from './OfferEditPage';

vi.mock('../../api/endpoints', () => ({
  getOffer: vi.fn(),
  getRfq: vi.fn(),
  replaceOfferLines: vi.fn(),
  updateOffer: vi.fn(),
}));

const getOfferMock = vi.mocked(getOffer);
const getRfqMock = vi.mocked(getRfq);
const updateOfferMock = vi.mocked(updateOffer);
const replaceOfferLinesMock = vi.mocked(replaceOfferLines);

function renderEdit() {
  return renderScreen(<OfferEditPage />, {
    path: '/offers/:offerId/edit',
    route: `/offers/${OFFER_ID}/edit`,
    extraRoutes: [{ path: '/offers/:offerId', element: <div>Dettaglio offerta</div> }],
  });
}

describe('OfferEditPage', () => {
  beforeEach(() => {
    getOfferMock.mockReset();
    getRfqMock.mockReset();
    updateOfferMock.mockReset();
    replaceOfferLinesMock.mockReset();
    getOfferMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    getRfqMock.mockResolvedValue(rfqDetail({ status: 'SENT' }));
  });

  it('precompila righe e validità, salva testata e righe e torna al dettaglio', async () => {
    const user = userEvent.setup();
    updateOfferMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    replaceOfferLinesMock.mockResolvedValue(offerDetail({ status: 'DRAFT' }));
    renderEdit();

    expect(await screen.findByText("Modifica righe dell'offerta")).toBeInTheDocument();
    const row1 = screen.getByRole('group', { name: 'Riga 1' });
    expect(within(row1).getByLabelText('Prezzo unitario')).toHaveValue('25');
    expect(within(row1).getByLabelText('Giorni di consegna')).toHaveValue('5');

    fireEvent.change(within(row1).getByLabelText('Prezzo unitario'), {
      target: { value: '26,50' },
    });
    await user.clear(screen.getAllByLabelText('Nota (facoltativa)')[0]);
    await user.type(screen.getAllByLabelText('Nota (facoltativa)')[0], 'Nota aggiornata');
    fireEvent.change(screen.getByLabelText("Validità dell'offerta"), {
      target: { value: '2027-01-31' },
    });
    await user.click(screen.getByRole('button', { name: 'Salva modifiche' }));

    await waitFor(() =>
      expect(updateOfferMock).toHaveBeenCalledWith(OFFER_ID, {
        validUntil: '2027-01-31',
        note: 'Nota aggiornata',
      }),
    );
    await waitFor(() =>
      expect(replaceOfferLinesMock).toHaveBeenCalledWith(OFFER_ID, [
        { rfqLineId: 'rfq-line-1', unitPrice: 26.5, leadTimeDays: 5, note: null },
        { rfqLineId: 'rfq-line-2', unitPrice: 10.005, leadTimeDays: 7, note: null },
      ]),
    );
    expect(await screen.findByText('Dettaglio offerta')).toBeInTheDocument();
  });

  it('fuori dalla bozza non mostra il modulo', async () => {
    getOfferMock.mockResolvedValue(offerDetail({ status: 'SUBMITTED' }));
    renderEdit();

    expect(await screen.findByText("L'offerta non è più in bozza")).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Salva modifiche' })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: "Apri l'offerta" })).toHaveAttribute(
      'href',
      `/offers/${OFFER_ID}`,
    );
  });
});
