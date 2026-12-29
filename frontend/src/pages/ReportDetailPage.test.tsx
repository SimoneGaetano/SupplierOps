import { screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getReport } from '../api/endpoints';
import type { SupplierReportDetailResponse } from '../api/types';
import { renderScreen } from '../test/helpers';
import { ReportDetailPage } from './ReportDetailPage';

vi.mock('../api/endpoints', () => ({
  getReport: vi.fn(),
}));

const getReportMock = vi.mocked(getReport);

function metric(value: number | null, numerator = 0, denominator = 0) {
  return { value, numerator, denominator };
}

function detail(overrides: Partial<SupplierReportDetailResponse['metrics']> = {}) {
  return {
    supplierId: 's1',
    supplierName: 'Fornitore Uno',
    from: '2026-10-01',
    to: '2026-12-31',
    metrics: {
      onTimeDeliveryRate: metric(0.75, 3, 4),
      fillRate: metric(0.8, 8, 10),
      averageLeadTimeDays: metric(6, 5, 5),
      incidentRate: metric(0.25, 1, 4),
      ...overrides,
    },
    counts: {
      approvedOrders: 4,
      completedOrders: 2,
      deliveredOrders: 3,
      deliveredOrderLines: 7,
      openIncidents: 1,
      incidentsByType: {
        LATE_DELIVERY: 3,
        SHORT_QUANTITY: 0,
        DAMAGED_GOODS: 1,
        WRONG_ITEM: 0,
        OTHER: 0,
      },
    },
  } satisfies SupplierReportDetailResponse;
}

function renderDetail() {
  return renderScreen(<ReportDetailPage />, {
    path: '/reports/:supplierId',
    route: '/reports/s1',
  });
}

describe('ReportDetailPage', () => {
  beforeEach(() => {
    getReportMock.mockReset();
  });

  it('mantiene 4 card, flusso ordini a 3 riquadri e incidenti a chip, con conteggi interi', async () => {
    getReportMock.mockResolvedValue(detail());
    renderDetail();

    expect(await screen.findByText('Fornitore Uno')).toBeInTheDocument();
    for (const title of ['Puntualità', 'Fill rate', 'Lead time medio', 'Tasso incidenti']) {
      expect(screen.getByRole('heading', { name: title, level: 2 })).toBeInTheDocument();
    }
    expect(document.querySelectorAll('.kpi-card')).toHaveLength(6);
    expect(document.querySelectorAll('.kpi-card-link')).toHaveLength(0);

    // Anelli senza bordi né outline quadrati attorno all'SVG.
    const gauge = screen.getByRole('img', { name: 'Puntualità: 75,0%' });
    expect(gauge).toHaveClass('kpi-gauge', 'border-0', 'outline-none');
    expect(gauge.querySelector('svg')).toHaveClass('border-0', 'outline-none');
    expect(screen.getByText('8 ricevuti su 10 ordinati')).toBeInTheDocument();
    expect(screen.getByText('3 / 4')).toBeInTheDocument();
    expect(screen.getByText('1 / 4 · più basso è meglio')).toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Lead time medio: 6,0 gg' })).toBeInTheDocument();
    expect(screen.getByText('Lead time medio').closest('.kpi-card')).toHaveTextContent('6,0 gg');

    const flow = screen.getByRole('region', { name: 'Flusso ordini' });
    expect(flow.textContent).toMatch(/4\s*Approvati/);
    expect(flow.textContent).toMatch(/3\s*Con consegna/);
    expect(flow.textContent).toMatch(/2\s*Completati/);
    expect(flow.textContent).toContain('7 righe con consegna');
    expect(flow.textContent).not.toContain('4,0');
    expect(flow.querySelectorAll('.kpi-node')).toHaveLength(3);
    expect(flow.querySelectorAll('.kpi-link')).toHaveLength(2);

    const incidents = screen.getByRole('region', { name: 'Incidenti per tipo' });
    expect(within(incidents).getByText('Incidenti per tipo · 1 aperto')).toBeInTheDocument();
    const late = within(incidents)
      .getByText(/Ritardo:/)
      .closest('li');
    expect(late).toHaveTextContent('Ritardo: 3');
    expect(late).toHaveClass('border-warning', 'bg-warning-soft', 'font-bold');
    const missing = within(incidents)
      .getByText(/Quantità mancante:/)
      .closest('li');
    expect(missing).toHaveTextContent('Quantità mancante: 0');
    expect(missing).toHaveClass('border-border');
    expect(
      within(incidents)
        .getByText(/Merce danneggiata:/)
        .closest('li'),
    ).toHaveTextContent('Merce danneggiata: 1');
    expect(within(incidents).getAllByRole('listitem')).toHaveLength(5);
    expect(incidents.textContent).not.toContain('3,0');
  });

  it('con lead time null la scala resta senza indicatore e dice «nessun dato»', async () => {
    getReportMock.mockResolvedValue(detail({ averageLeadTimeDays: metric(null, 0, 0) }));
    const { container } = renderDetail();

    expect(
      await screen.findByRole('img', { name: 'Lead time medio: nessun dato nel periodo' }),
    ).toBeInTheDocument();
    expect(container.querySelector('.lead-time-marker')).toBeNull();
    expect(container.textContent).not.toContain('0,0 gg');
  });
});
