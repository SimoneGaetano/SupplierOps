import { screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { listReports } from '../api/endpoints';
import type { SupplierReportResponse } from '../api/types';
import { renderScreen } from '../test/helpers';
import { ReportsPage } from './ReportsPage';

vi.mock('../api/endpoints', () => ({
  listReports: vi.fn(),
}));

const listReportsMock = vi.mocked(listReports);

function metric(value: number | null) {
  return { value, numerator: 0, denominator: 0 };
}

function row(
  supplierId: string,
  supplierName: string,
  values: { onTime: number | null; fill: number | null; incident: number | null },
): SupplierReportResponse {
  return {
    supplierId,
    supplierName,
    metrics: {
      onTimeDeliveryRate: metric(values.onTime),
      fillRate: metric(values.fill),
      averageLeadTimeDays: metric(4),
      incidentRate: metric(values.incident),
    },
  };
}

describe('ReportsPage', () => {
  beforeEach(() => {
    listReportsMock.mockReset();
  });

  it('elenco KPI: card fornitore con avatar, quattro indicatori e traccia tratteggiata per i null', async () => {
    const rows = [
      row('s2', 'Zeta S.p.A.', { onTime: null, fill: 0.5, incident: 0.25 }),
      row('s1', 'Alfa S.r.l.', { onTime: 0.8, fill: 1, incident: 0 }),
    ];
    listReportsMock.mockResolvedValue({
      content: rows,
      page: 0,
      size: 10,
      totalElements: 2,
      totalPages: 1,
    });

    const { container } = renderScreen(<ReportsPage />, { route: '/reports', path: '/reports' });

    expect(
      await screen.findByRole('heading', { name: 'KPI per fornitore', level: 1 }),
    ).toBeInTheDocument();
    expect(await screen.findByText('Ultimi 90 giorni · 2 fornitori')).toBeInTheDocument();

    // Filtri e paginazione restano al loro posto.
    expect(screen.getByLabelText('Dal (data di business)')).toBeInTheDocument();
    expect(screen.getByLabelText('Al (data di business)')).toBeInTheDocument();
    expect(screen.getByLabelText('Ordina per fornitore')).toBeInTheDocument();
    expect(screen.getByText(/Pagina 1 di 1/)).toBeInTheDocument();
    expect(screen.queryByText('Confronto indicatori')).not.toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();

    // Una card per fornitore (più quella dei filtri), nello stesso ordine del server.
    const cards = Array.from(container.querySelectorAll('.kpi-card'));
    expect(cards).toHaveLength(3);
    const supplierHeadings = screen.getAllByRole('heading', { level: 2 });
    expect(supplierHeadings.map((heading) => heading.textContent)).toEqual([
      'Zeta S.p.A.',
      'Alfa S.r.l.',
    ]);
    expect(cards[1].textContent).toContain('ZS');
    expect(cards[2].textContent).toContain('AS');
    for (const card of cards.slice(1)) {
      expect(card.textContent).toContain('Puntualità');
      expect(card.textContent).toContain('Fill rate');
      expect(card.textContent).toContain('Lead time medio');
      expect(card.textContent).toContain('Tasso incidenti');
      expect(card).toHaveClass('kpi-card-link');
    }
    // Solo la card del fornitore è cliccabile (niente hover sulla card filtri).
    expect(cards[0]).not.toHaveClass('kpi-card-link');

    const detailLinks = screen.getAllByRole('link');
    expect(detailLinks).toHaveLength(2);
    expect(detailLinks[0]).toHaveAccessibleName('Apri KPI di Zeta S.p.A.');
    expect(detailLinks[0]).toHaveAttribute('href', '/reports/s2');
    expect(detailLinks[0]).toHaveClass('kpi-card', 'kpi-card-link');
    expect(detailLinks[1]).toHaveAccessibleName('Apri KPI di Alfa S.r.l.');
    expect(detailLinks[1]).toHaveAttribute('href', '/reports/s1');
    expect(screen.queryByText(/Dettaglio/)).not.toBeInTheDocument();

    // Barrette sottili da 6px sotto i tre indicatori, traccia piena bg-border.
    const tracks = Array.from(container.querySelectorAll('.kpi-track'));
    expect(tracks).toHaveLength(6);
    tracks.forEach((track) => expect(track).toHaveClass('h-1.5'));

    // Il null ha traccia neutra tratteggiata e nessun riempimento (mai 0%).
    const emptyTrack = screen.getByRole('img', { name: 'Zeta S.p.A.: puntualità: nessun dato' });
    expect(emptyTrack).toHaveClass('kpi-track-empty');
    expect(emptyTrack).not.toHaveClass('bg-border');
    expect(emptyTrack.querySelector('.kpi-fill')).toBeNull();

    const filledTrack = screen.getByRole('img', { name: 'Zeta S.p.A.: fill rate: 50,0%' });
    expect(filledTrack).toHaveClass('bg-border');
    expect(filledTrack.querySelector('.kpi-fill')).toHaveStyle({ width: '50%' });

    const fills = Array.from(container.querySelectorAll('.kpi-fill'));
    expect(fills).toHaveLength(5);
    expect(fills.filter((fill) => fill.className.includes('bg-success'))).toHaveLength(1);
    expect(fills.filter((fill) => fill.className.includes('bg-primary'))).toHaveLength(2);
    expect(fills.filter((fill) => fill.className.includes('bg-warning'))).toHaveLength(2);
    // Lo zero vero resta scritto e ha una barra a larghezza 0, non un'assenza di dato.
    expect(screen.getByText('0,0%')).toBeInTheDocument();
    expect((fills[4] as HTMLElement).style.width).toBe('0%');

    expect(screen.getByText('50,0%')).toBeInTheDocument();
    expect(screen.getByText('—')).toBeInTheDocument();
    expect(screen.getAllByText('4,0 gg')).toHaveLength(2);
  });
});
