import { render, screen } from '@testing-library/react';
import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

import type { SupplierReportResponse } from '../../api/types';
import { HorizontalBar } from './HorizontalBar';
import { IncidentBreakdownChart } from './IncidentBreakdownChart';
import { KpiGauge } from './KpiGauge';
import { LeadTimeScale } from './LeadTimeScale';
import { OrderFunnelChart } from './OrderFunnelChart';
import { OrderProgressBar } from './OrderProgressBar';
import { SupplierMetricsChart } from './SupplierMetricsChart';

// Il foglio di stile è letto dal disco (i test girano dalla cartella `frontend/`): serve a
// verificare che le animazioni dei grafici restino spente con `prefers-reduced-motion: reduce`.
const chartCss = readFileSync('src/index.css', 'utf8');

describe('grafici SVG/CSS', () => {
  it('HorizontalBar: barra proporzionale con testo e aria-label, nessun 0% quando il dato manca', () => {
    const { container, rerender } = render(
      <HorizontalBar label="Puntualità" ratio={0.8} text="80,0%" tone="success" />,
    );
    expect(screen.getByRole('img', { name: 'Puntualità: 80,0%' })).toBeInTheDocument();
    const fill = container.querySelector('.chart-bar-fill') as HTMLElement;
    expect(fill).not.toBeNull();
    expect(fill.style.width).toBe('80%');
    expect(fill.className).toContain('bg-success');

    rerender(<HorizontalBar label="Puntualità" ratio={null} text="—" tone="success" />);
    expect(screen.getByRole('img', { name: 'Puntualità: nessun dato' })).toBeInTheDocument();
    expect(container.querySelector('.chart-bar-fill')).toBeNull();
    expect(container.textContent).not.toContain('0%');
  });

  it('HorizontalBar thin: h-1.5 e traccia tratteggiata quando il valore manca', () => {
    const { container, rerender } = render(
      <HorizontalBar
        label="Fill rate"
        ratio={0.5}
        text="50,0%"
        tone="primary"
        thin
        dashedWhenEmpty
      />,
    );
    expect(container.querySelector('.chart-bar-track')).toHaveClass('h-1.5', 'bg-surface-muted');

    rerender(
      <HorizontalBar label="Fill rate" ratio={null} text="—" tone="primary" thin dashedWhenEmpty />,
    );
    const track = container.querySelector('.chart-bar-track');
    expect(track).toHaveClass('h-1.5', 'bg-surface-muted', 'border-dashed', 'border-border');
    expect(track?.querySelector('.chart-bar-fill')).toBeNull();
  });

  it('KpiGauge: anello senza bordi né outline quadrati attorno all’SVG', () => {
    const { container } = render(<KpiGauge label="Fill rate" value={0.5} tone="primary" />);
    expect(container.querySelector('.kpi-gauge')).toHaveClass('border-0', 'outline-none');
    expect(container.querySelector('.kpi-gauge svg')).toHaveClass(
      'border-0',
      'outline-none',
      'pointer-events-none',
    );
  });

  it('KpiGauge: anello con percentuale; con null resta «—» e nessun arco', () => {
    const { container, rerender } = render(
      <KpiGauge label="Fill rate" value={0.5} tone="primary" />,
    );
    expect(screen.getByRole('img', { name: 'Fill rate: 50,0%' })).toBeInTheDocument();
    expect(container.textContent).toContain('50,0%');
    const arc = container.querySelector('.chart-gauge-arc') as SVGCircleElement;
    expect(arc).not.toBeNull();
    expect(arc.getAttribute('stroke-dasharray')).toBe('50 100');
    expect(arc.style.getPropertyValue('--gauge-dash')).toBe('50');

    rerender(<KpiGauge label="Fill rate" value={null} tone="primary" />);
    expect(
      screen.getByRole('img', { name: 'Fill rate: nessun dato nel periodo' }),
    ).toBeInTheDocument();
    expect(container.textContent).toContain('—');
    expect(container.textContent).not.toContain('0%');
    expect(container.querySelector('.chart-gauge-arc')).toBeNull();
    expect(container.querySelector('svg circle')?.getAttribute('stroke-dasharray')).toBe('4 8');

    // Zero vero e assenza di dati sono cose diverse: lo zero si scrive, l'anello resta vuoto.
    rerender(<KpiGauge label="Fill rate" value={0} tone="primary" />);
    expect(container.textContent).toContain('0,0%');
    expect(container.querySelector('.chart-gauge-arc')).toBeNull();
  });

  it('IncidentBreakdownChart: istogramma verticale con griglia tratteggiata e conteggi interi', () => {
    const labels = { LATE_DELIVERY: 'Ritardo', DAMAGED_GOODS: 'Merce danneggiata' };
    const { container, rerender } = render(
      <IncidentBreakdownChart counts={{ LATE_DELIVERY: 3, DAMAGED_GOODS: 1 }} labels={labels} />,
    );
    expect(
      screen.getByRole('img', { name: 'Incidenti per tipo — Ritardo: 3; Merce danneggiata: 1' }),
    ).toBeInTheDocument();
    expect(container.querySelectorAll('.chart-column')).toHaveLength(2);
    expect(container.querySelector('.chart-column')?.getAttribute('class')).toContain(
      'group-hover:opacity-70',
    );
    expect(container.textContent).toContain('3');
    expect(container.textContent).not.toContain('3,0');
    // Asse Y a interi 0..3, griglia orizzontale tratteggiata.
    const grid = container.querySelectorAll('.chart-grid-line');
    expect(grid).toHaveLength(4);
    grid.forEach((line) => expect(line.getAttribute('stroke-dasharray')).toBe('3 4'));

    rerender(
      <IncidentBreakdownChart counts={{ LATE_DELIVERY: 0, DAMAGED_GOODS: 0 }} labels={labels} />,
    );
    expect(screen.getByText(/ripartizione non applicabile/)).toBeInTheDocument();
    expect(
      screen.getByRole('img', { name: 'Incidenti per tipo — Ritardo: 0; Merce danneggiata: 0' }),
    ).toBeInTheDocument();
    expect(container.querySelectorAll('.chart-column')).toHaveLength(0);
    expect(container.textContent).not.toContain('%');
  });

  it('OrderFunnelChart: funnel a tre fasce con conteggi interi e percentuali di passaggio reali', () => {
    const { container, rerender } = render(
      <OrderFunnelChart approved={4} delivered={3} completed={2} />,
    );
    expect(
      screen.getByRole('img', {
        name: 'Imbuto degli ordini — Approvati: 4; Con consegna: 3, 75,0% degli approvati; Completati: 2, 66,7% dei consegnati',
      }),
    ).toBeInTheDocument();
    expect(container.querySelectorAll('.chart-funnel-band')).toHaveLength(3);
    expect(container.querySelectorAll('.chart-funnel-zero')).toHaveLength(0);
    // Colori pieni della legenda (token del tema) e leggera trasparenza.
    const bands = Array.from(container.querySelectorAll('.chart-funnel-band'));
    expect(bands.map((band) => band.getAttribute('style'))).toEqual([
      'fill: var(--so-primary);',
      'fill: var(--so-info);',
      'fill: var(--so-success);',
    ]);
    bands.forEach((band) => expect(band.getAttribute('fill-opacity')).toBe('0.85'));
    expect(container.textContent).not.toContain('4,0');
    expect(container.textContent).toContain('75,0% degli approvati');
    expect(container.textContent).toContain('66,7% dei consegnati');

    // Con consegna a 1 e completati a 0: «Con consegna» resta una fascia piena, non un triangolo;
    // i completati sono una traccia neutra tratteggiata, visibile.
    rerender(<OrderFunnelChart approved={1} delivered={1} completed={0} />);
    const fullBands = Array.from(container.querySelectorAll('.chart-funnel-band'));
    expect(fullBands).toHaveLength(2);
    expect(fullBands.map((band) => band.getAttribute('width'))).toEqual(['300', '300']);
    expect(container.querySelectorAll('.chart-funnel-zero')).toHaveLength(1);
    expect(container.querySelector('.chart-funnel-zero')?.getAttribute('stroke-dasharray')).toBe(
      '4 3',
    );

    // Con consegna a zero: 0,0% è reale sugli approvati; il passaggio successivo è «—», mai 0%.
    rerender(<OrderFunnelChart approved={4} delivered={0} completed={0} />);
    expect(screen.getByRole('img', { name: /Completati: 0, —$/ })).toBeInTheDocument();
    expect(container.textContent).toContain('0,0% degli approvati');
    expect(container.querySelectorAll('.chart-funnel-band')).toHaveLength(1);
    expect(container.querySelectorAll('.chart-funnel-zero')).toHaveLength(2);

    rerender(<OrderFunnelChart approved={0} delivered={0} completed={0} />);
    expect(screen.getByText(/imbuto non applicabile/)).toBeInTheDocument();
    expect(screen.queryByRole('img', { name: /Imbuto degli ordini/ })).not.toBeInTheDocument();
    expect(container.textContent).not.toContain('%');
  });

  it('LeadTimeScale: tacche 0/7/14/30+ e indicatore sul valore reale; null = stato vuoto', () => {
    const { container, rerender } = render(<LeadTimeScale value={12.5} />);
    expect(screen.getByRole('img', { name: 'Lead time medio: 12,5 gg' })).toBeInTheDocument();
    expect(screen.getByText('0')).toBeInTheDocument();
    expect(screen.getByText('7')).toBeInTheDocument();
    expect(screen.getByText('14')).toBeInTheDocument();
    expect(screen.getByText('30+')).toBeInTheDocument();
    const marker = container.querySelector('.lead-time-marker circle');
    expect(marker?.getAttribute('cx')).toBe('72.66666666666667');
    expect(
      (container.querySelector('.lead-time-marker') as SVGElement).style.getPropertyValue(
        '--lead-start',
      ),
    ).toBe(`${16 - 72.66666666666667}px`);

    rerender(<LeadTimeScale value={null} />);
    expect(
      screen.getByRole('img', { name: 'Lead time medio: nessun dato nel periodo' }),
    ).toBeInTheDocument();
    expect(container.querySelector('.lead-time-marker')).toBeNull();
    expect(container.textContent).not.toContain('0,0 gg');

    // Oltre i 30 giorni l'indicatore resta in fondo alla scala «30+».
    rerender(<LeadTimeScale value={45} />);
    expect(screen.getByRole('img', { name: 'Lead time medio: 45,0 gg' })).toBeInTheDocument();
    expect(container.querySelector('.lead-time-marker circle')?.getAttribute('cx')).toBe('152');
  });

  it('SupplierMetricsChart: colonne raggruppate nell’ordine ricevuto, griglia 0–100% e traccia tratteggiata per null', () => {
    const metric = (value: number | null) => ({ value, numerator: 0, denominator: 0 });
    const rows: SupplierReportResponse[] = [
      {
        supplierId: 's2',
        supplierName: 'Zeta S.p.A.',
        metrics: {
          onTimeDeliveryRate: metric(null),
          fillRate: metric(0.5),
          averageLeadTimeDays: metric(4),
          incidentRate: metric(0.25),
        },
      },
      {
        supplierId: 's1',
        supplierName: 'Alfa S.r.l.',
        metrics: {
          onTimeDeliveryRate: metric(0.8),
          fillRate: metric(1),
          averageLeadTimeDays: metric(null),
          incidentRate: metric(0),
        },
      },
    ];
    const { container } = render(<SupplierMetricsChart rows={rows} />);
    const chart = screen.getByRole('img', { name: /Confronto indicatori per fornitore/ });
    // Ordine delle righe invariato (sort=supplierName lato server): Zeta prima di Alfa, nessuna classifica.
    expect(chart).toHaveAccessibleName(/Zeta S\.p\.A\..*Alfa S\.r\.l\./);
    expect(screen.getByText('Puntualità')).toBeInTheDocument();
    expect(screen.getByText('Fill rate')).toBeInTheDocument();
    expect(screen.getByText('Tasso incidenti')).toBeInTheDocument();
    expect(screen.getByText('Nessun dato (—)')).toBeInTheDocument();
    // Griglia 0%, 25%, 50%, 75%, 100%.
    expect(container.querySelectorAll('.chart-grid-line')).toHaveLength(5);
    ['0%', '25%', '50%', '75%', '100%'].forEach((tick) =>
      expect(screen.getByText(tick)).toBeInTheDocument(),
    );
    // Il null non diventa una colonna a 0%: traccia tratteggiata e «—».
    expect(container.querySelectorAll('.chart-comparison-null-track')).toHaveLength(1);
    const bars = Array.from(container.querySelectorAll('.chart-comparison-bar'));
    expect(bars).toHaveLength(5);
    // Riempimento con i token della legenda (non bianco da currentColor).
    const fills = bars.map((bar) => bar.getAttribute('style'));
    expect(fills.filter((fill) => fill === 'fill: var(--so-success);')).toHaveLength(1);
    expect(fills.filter((fill) => fill === 'fill: var(--so-primary);')).toHaveLength(2);
    expect(fills.filter((fill) => fill === 'fill: var(--so-warning);')).toHaveLength(2);
    const titles = Array.from(container.querySelectorAll('title')).map(
      (title) => title.textContent,
    );
    expect(titles).toContain('Zeta S.p.A. — Puntualità: —');
    expect(titles).toContain('Alfa S.r.l. — Puntualità: 80,0%');
    expect(titles).toContain('Alfa S.r.l. — Tasso incidenti: 0,0%');
    expect(screen.getByText('—', { selector: 'text' })).toBeInTheDocument();

    // Grafico compatto e spazio sufficiente sotto l'asse X per due righe di nome.
    const svg = container.querySelector('svg');
    expect(svg).toHaveClass('max-h-64');
    expect(svg?.getAttribute('viewBox')).toBe('0 0 640 248');
    const supplierLabels = Array.from(container.querySelectorAll('svg text')).filter((text) =>
      ['Zeta S.p.A.', 'Alfa S.r.l.', 'Zeta', 'Alfa'].includes(text.textContent ?? ''),
    );
    expect(supplierLabels.length).toBeGreaterThanOrEqual(2);
    supplierLabels.forEach((label) => {
      expect(Number(label.getAttribute('y'))).toBeLessThanOrEqual(248 - 10);
    });
  });

  it('OrderProgressBar: conta le righe completate e usa il tono dello stato', () => {
    const lines = [
      { quantityOrdered: 10, quantityReceived: 10 },
      { quantityOrdered: 100, quantityReceived: 40 },
    ];
    const { container, rerender } = render(
      <OrderProgressBar status="PARTIALLY_RECEIVED" lines={lines} />,
    );
    expect(screen.getByText('1 / 2 righe completate')).toBeInTheDocument();
    expect(
      screen.getByRole('img', { name: "Avanzamento dell'adempimento: 1 / 2 righe completate" }),
    ).toBeInTheDocument();
    const fill = container.querySelector('.chart-bar-fill') as HTMLElement;
    expect(fill.style.width).toBe('50%');
    expect(fill.className).toContain('bg-warning');

    rerender(
      <OrderProgressBar
        status="RECEIVED"
        lines={lines.map((line) => ({ ...line, quantityReceived: line.quantityOrdered }))}
      />,
    );
    expect(screen.getByText('2 / 2 righe completate')).toBeInTheDocument();
    expect((container.querySelector('.chart-bar-fill') as HTMLElement).className).toContain(
      'bg-success',
    );
  });

  it('le animazioni dei grafici sono spente con prefers-reduced-motion: reduce', () => {
    expect(chartCss).toMatch(/\.chart-bar-fill\s*\{[^}]*animation:/);
    expect(chartCss).toMatch(/\.chart-gauge-arc\s*\{[^}]*animation:/);
    expect(chartCss).toMatch(
      /@media \(prefers-reduced-motion: reduce\)\s*\{\s*\.chart-bar-fill,\s*\.chart-gauge-arc\s*\{\s*animation: none;/,
    );
    expect(chartCss).toMatch(/\.kpi-card\s*\{[^}]*animation:/);
    expect(chartCss).toMatch(
      /@keyframes chart-gauge-grow\s*\{\s*from\s*\{\s*stroke-dasharray: 0 100;/,
    );
    expect(chartCss).toMatch(/\.lead-time-marker\s*\{[^}]*animation:/);
    expect(chartCss).toMatch(
      /@media \(prefers-reduced-motion: reduce\)\s*\{\s*\.kpi-card,\s*\.kpi-fill,\s*\.kpi-link,\s*\.lead-time-marker\s*\{\s*animation: none;/,
    );
    // Hover solo sulla card cliccabile del fornitore, mai sulle altre card.
    expect(chartCss).toMatch(/\.kpi-card-link:hover\s*\{[^}]*border-color:/);
    expect(chartCss).not.toMatch(/\.kpi-card:hover/);
  });
});
