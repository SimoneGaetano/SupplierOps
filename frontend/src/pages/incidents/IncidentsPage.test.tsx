import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { listIncidents } from '../../api/endpoints';
import { incidentSummary, pageOf } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { IncidentsPage } from './IncidentsPage';

vi.mock('../../api/endpoints', () => ({ listIncidents: vi.fn() }));

const listIncidentsMock = vi.mocked(listIncidents);

describe('IncidentsPage', () => {
  beforeEach(() => {
    listIncidentsMock.mockReset();
  });

  it('mostra gli incidenti con ordine, tipo, stato e collegamenti', async () => {
    listIncidentsMock.mockResolvedValue(pageOf([incidentSummary()]));
    renderScreen(<IncidentsPage />, { path: '/incidents', route: '/incidents' });

    expect(
      await screen.findByRole('link', { name: 'Ritardo nella consegna dei guanti' }),
    ).toHaveAttribute('href', '/incidents/incident-1');
    expect(screen.getByRole('link', { name: 'PO-2026-000001' })).toHaveAttribute(
      'href',
      '/orders/order-1',
    );
    const table = await screen.findByRole('table');
    expect(within(table).getByText('Ritardo nella consegna')).toBeInTheDocument();
    expect(within(table).getByText('Aperto')).toBeInTheDocument();
    expect(listIncidentsMock).toHaveBeenCalledWith({
      page: 0,
      size: 10,
      sort: 'openedAt,desc',
      status: undefined,
      type: undefined,
    });
  });

  it('filtra per stato e tipo e «Rimuovi i filtri» azzera i filtri', async () => {
    const user = userEvent.setup();
    listIncidentsMock.mockImplementation((params) =>
      Promise.resolve(params.status === 'RESOLVED' ? pageOf([]) : pageOf([incidentSummary()])),
    );
    renderScreen(<IncidentsPage />, { path: '/incidents', route: '/incidents' });

    expect(await screen.findByText('Ritardo nella consegna dei guanti')).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Stato'), 'RESOLVED');

    expect(
      await screen.findByText('Non ci sono incidenti che corrispondono ai filtri selezionati.'),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(listIncidentsMock).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: 'RESOLVED' }),
      ),
    );

    await user.click(screen.getByRole('button', { name: 'Rimuovi i filtri' }));
    expect(await screen.findByText('Ritardo nella consegna dei guanti')).toBeInTheDocument();
    await waitFor(() =>
      expect(listIncidentsMock).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: undefined, type: undefined }),
      ),
    );
  });

  it('il filtro per tipo passa il tipo all’API', async () => {
    const user = userEvent.setup();
    listIncidentsMock.mockResolvedValue(pageOf([incidentSummary({ type: 'DAMAGED_GOODS' })]));
    renderScreen(<IncidentsPage />, { path: '/incidents', route: '/incidents' });

    expect(await screen.findByText('Ritardo nella consegna dei guanti')).toBeInTheDocument();
    expect(
      within(await screen.findByRole('table')).getByText('Merce danneggiata'),
    ).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Tipo'), 'DAMAGED_GOODS');
    await waitFor(() =>
      expect(listIncidentsMock).toHaveBeenLastCalledWith(
        expect.objectContaining({ type: 'DAMAGED_GOODS' }),
      ),
    );
  });

  it('un errore mostra il codice vero e «Riprova» ricarica', async () => {
    const user = userEvent.setup();
    listIncidentsMock
      .mockRejectedValueOnce(apiError(403, 'access_denied', 'Accesso negato'))
      .mockResolvedValueOnce(pageOf([incidentSummary()]));
    renderScreen(<IncidentsPage />, { path: '/incidents', route: '/incidents' });

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Impossibile caricare gli incidenti');
    expect(alert).toHaveTextContent('access_denied');

    await user.click(screen.getByRole('button', { name: /Riprova/ }));
    expect(await screen.findByText('Ritardo nella consegna dei guanti')).toBeInTheDocument();
  });
});
