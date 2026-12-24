import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { listRfqs } from '../../api/endpoints';
import { pageOf, rfqResponse } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { RfqsPage } from './RfqsPage';

vi.mock('../../api/endpoints', () => ({ listRfqs: vi.fn() }));

const listRfqsMock = vi.mocked(listRfqs);

describe('RfqsPage', () => {
  beforeEach(() => {
    listRfqsMock.mockReset();
  });

  it('mostra le richieste con stato, scadenza e collegamento al dettaglio', async () => {
    listRfqsMock.mockResolvedValue(
      pageOf([
        rfqResponse(),
        rfqResponse({
          id: 'rfq-2',
          number: 'RFQ-2026-000002',
          title: 'Servizi di pulizia',
          status: 'AWARDED',
          dueDate: '2027-01-15',
        }),
      ]),
    );
    renderScreen(<RfqsPage />, { path: '/rfqs', route: '/rfqs' });

    expect(await screen.findByRole('link', { name: 'RFQ-2026-000001' })).toHaveAttribute(
      'href',
      '/rfqs/rfq-1',
    );
    expect(screen.getByText('Materiale di consumo')).toBeInTheDocument();
    // «Bozza» e «Aggiudicata» compaiono anche fra le opzioni del filtro di stato.
    expect(screen.getAllByText('Bozza').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Aggiudicata').length).toBeGreaterThan(0);
    expect(screen.getByText('31/12/2026')).toBeInTheDocument();
    expect(screen.getByText('2 totali')).toBeInTheDocument();
    expect(listRfqsMock).toHaveBeenCalledWith({
      page: 0,
      size: 10,
      q: undefined,
      status: undefined,
      sort: 'createdAt,desc',
    });
  });

  it('«Nuova richiesta di offerta» è visibile a BUYER e PROCUREMENT_MANAGER', async () => {
    listRfqsMock.mockResolvedValue(pageOf([]));
    const buyerView = renderScreen(<RfqsPage />, { path: '/rfqs', route: '/rfqs' });
    expect(await screen.findByRole('link', { name: 'Nuova richiesta di offerta' })).toHaveAttribute(
      'href',
      '/rfqs/new',
    );
    buyerView.unmount();

    renderScreen(<RfqsPage />, {
      path: '/rfqs',
      route: '/rfqs',
      roles: ['PROCUREMENT_MANAGER'],
    });
    expect(
      await screen.findByRole('link', { name: 'Nuova richiesta di offerta' }),
    ).toBeInTheDocument();
  });

  it('VIEWER e ADMIN non vedono pulsanti di scrittura', async () => {
    listRfqsMock.mockResolvedValue(pageOf([rfqResponse()]));
    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderScreen(<RfqsPage />, { path: '/rfqs', route: '/rfqs', roles });
      expect(await screen.findByRole('link', { name: 'RFQ-2026-000001' })).toBeInTheDocument();
      expect(
        screen.queryByRole('link', { name: 'Nuova richiesta di offerta' }),
      ).not.toBeInTheDocument();
      view.unmount();
    }
  });

  it('filtra per stato, mostra lo stato vuoto e «Rimuovi i filtri» azzera il filtro', async () => {
    const user = userEvent.setup();
    listRfqsMock.mockImplementation((params) =>
      Promise.resolve(params.status === 'CLOSED' ? pageOf([]) : pageOf([rfqResponse()])),
    );
    renderScreen(<RfqsPage />, { path: '/rfqs', route: '/rfqs' });

    expect(await screen.findByRole('link', { name: 'RFQ-2026-000001' })).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Stato'), 'CLOSED');

    expect(
      await screen.findByText('Non ci sono richieste che corrispondono ai filtri selezionati.'),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(listRfqsMock).toHaveBeenLastCalledWith(expect.objectContaining({ status: 'CLOSED' })),
    );

    await user.click(screen.getByRole('button', { name: 'Rimuovi i filtri' }));
    expect(await screen.findByRole('link', { name: 'RFQ-2026-000001' })).toBeInTheDocument();
    await waitFor(() =>
      expect(listRfqsMock).toHaveBeenLastCalledWith(expect.objectContaining({ status: undefined })),
    );
  });

  it('legge il termine q dall’indirizzo (dal «Vedi tutte le richieste» della ricerca)', async () => {
    listRfqsMock.mockResolvedValue(pageOf([rfqResponse()]));
    renderScreen(<RfqsPage />, { path: '/rfqs', route: '/rfqs?q=officina' });

    expect(screen.getByLabelText('Cerca per numero o titolo')).toHaveValue('officina');
    await waitFor(() =>
      expect(listRfqsMock).toHaveBeenCalledWith(expect.objectContaining({ q: 'officina' })),
    );
  });

  it('un errore mostra il codice vero e «Riprova» ricarica', async () => {
    const user = userEvent.setup();
    listRfqsMock
      .mockRejectedValueOnce(apiError(500, 'internal_error', 'Errore interno del server'))
      .mockResolvedValueOnce(pageOf([rfqResponse()]));
    renderScreen(<RfqsPage />, { path: '/rfqs', route: '/rfqs' });

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Impossibile caricare le richieste di offerta');
    expect(alert).toHaveTextContent('internal_error');

    await user.click(screen.getByRole('button', { name: /Riprova/ }));
    expect(await screen.findByRole('link', { name: 'RFQ-2026-000001' })).toBeInTheDocument();
  });
});
