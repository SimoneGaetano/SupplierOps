import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getIncident, rejectIncident, resolveIncident } from '../../api/endpoints';
import { DELIVERY_ID, INCIDENT_ID, incidentDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { IncidentDetailPage } from './IncidentDetailPage';

vi.mock('../../api/endpoints', () => ({
  getIncident: vi.fn(),
  rejectIncident: vi.fn(),
  resolveIncident: vi.fn(),
}));

const getIncidentMock = vi.mocked(getIncident);
const resolveIncidentMock = vi.mocked(resolveIncident);
const rejectIncidentMock = vi.mocked(rejectIncident);

function renderIncident(roles: string[] = ['BUYER']) {
  return renderScreen(<IncidentDetailPage />, {
    path: '/incidents/:incidentId',
    route: `/incidents/${INCIDENT_ID}`,
    roles,
  });
}

describe('IncidentDetailPage', () => {
  beforeEach(() => {
    getIncidentMock.mockReset();
    resolveIncidentMock.mockReset();
    rejectIncidentMock.mockReset();
  });

  it('mostra tipo, ordine, consegna contestata e, se chiuso, la nota di chiusura', async () => {
    getIncidentMock.mockResolvedValue(
      incidentDetail({
        status: 'RESOLVED',
        resolvedAt: '2026-12-07T09:00:00Z',
        resolvedBy: 'u2',
        resolutionNote: 'Merce sostituita dal fornitore',
      }),
    );
    renderIncident();

    expect(await screen.findByRole('heading', { name: 'Incidente' })).toBeInTheDocument();
    expect(screen.getByText('Risolto')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ordine PO-2026-000001' })).toHaveAttribute(
      'href',
      '/orders/order-1',
    );
    expect(screen.getByRole('link', { name: 'Apri la consegna contestata' })).toHaveAttribute(
      'href',
      `/deliveries/${DELIVERY_ID}`,
    );
    expect(screen.getByText('Merce sostituita dal fornitore')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Segna come risolto' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Respingi' })).not.toBeInTheDocument();
  });

  it('un incidente aperto mostra le azioni a chi scrive, non a VIEWER e ADMIN', async () => {
    getIncidentMock.mockResolvedValue(incidentDetail({ status: 'OPEN' }));

    const buyerView = renderIncident(['BUYER']);
    expect(await screen.findByRole('button', { name: 'Segna come risolto' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Respingi' })).toBeInTheDocument();
    buyerView.unmount();

    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderIncident(roles);
      expect(await screen.findByRole('heading', { name: 'Incidente' })).toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Segna come risolto' })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Respingi' })).not.toBeInTheDocument();
      view.unmount();
    }
  });

  it('«Segna come risolto» richiede la nota e poi mostra lo stato aggiornato', async () => {
    const user = userEvent.setup();
    getIncidentMock.mockResolvedValueOnce(incidentDetail({ status: 'OPEN' })).mockResolvedValue(
      incidentDetail({
        status: 'RESOLVED',
        resolvedAt: '2026-12-07T09:00:00Z',
        resolutionNote: 'Merce arrivata',
      }),
    );
    resolveIncidentMock.mockResolvedValue(incidentDetail({ status: 'RESOLVED' }));
    renderIncident();

    await user.click(await screen.findByRole('button', { name: 'Segna come risolto' }));
    await user.click(screen.getByRole('button', { name: 'Conferma risoluzione' }));
    expect(await screen.findByText('La nota di chiusura è obbligatoria')).toBeInTheDocument();
    expect(resolveIncidentMock).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText('Nota di chiusura (risolto)'), 'Merce arrivata');
    await user.click(screen.getByRole('button', { name: 'Conferma risoluzione' }));

    await waitFor(() =>
      expect(resolveIncidentMock).toHaveBeenCalledWith(INCIDENT_ID, 'Merce arrivata'),
    );
    expect((await screen.findAllByText('Risolto')).length).toBeGreaterThan(0);
  });

  it('«Respingi» chiude con la nota e mostra il codice resolution_note_required del server', async () => {
    const user = userEvent.setup();
    getIncidentMock.mockResolvedValue(incidentDetail({ status: 'OPEN' }));
    rejectIncidentMock.mockRejectedValue(
      apiError(409, 'resolution_note_required', 'La nota di chiusura è obbligatoria'),
    );
    renderIncident();

    await user.click(await screen.findByRole('button', { name: 'Respingi' }));
    await user.type(screen.getByLabelText('Nota di chiusura (respinto)'), '   ');
    await user.type(
      screen.getByLabelText('Nota di chiusura (respinto)'),
      'Contestazione non accolta',
    );
    await user.click(screen.getByRole('button', { name: 'Conferma rifiuto' }));

    await waitFor(() =>
      expect(rejectIncidentMock).toHaveBeenCalledWith(INCIDENT_ID, 'Contestazione non accolta'),
    );
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('resolution_note_required');
  });

  it('un errore nel caricamento mostra il codice vero e «Riprova»', async () => {
    getIncidentMock.mockRejectedValue(apiError(404, 'not_found', 'Incidente non trovato'));
    renderIncident();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent("Impossibile caricare l'incidente");
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
