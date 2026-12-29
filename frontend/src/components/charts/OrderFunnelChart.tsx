import { cx } from '../../lib/cx';
import { formatInteger, formatRatio } from '../../lib/format';
import type { ChartTone } from './HorizontalBar';

const WIDTH = 360;
const HEIGHT = 120;
const CENTER = WIDTH / 2;
const MAX_WIDTH = 300;
const TOP = 8;
const BAND_HEIGHT = 30;
const BAND_GAP = 8;
const ZERO_BAND_WIDTH = 52;

// Gli stessi colori della legenda: i token pieni del tema, non le varianti `-soft` (troppo
// scure in tema scuro). La trasparenza leggera ammorbidisce le fasce senza cambiarne la tinta.
const BAND_FILLS: Record<ChartTone, string> = {
  primary: 'var(--so-primary)',
  success: 'var(--so-success)',
  warning: 'var(--so-warning)',
  danger: 'var(--so-danger)',
  info: 'var(--so-info)',
  neutral: 'var(--so-text-muted)',
};

const DOTS: Record<ChartTone, string> = {
  primary: 'bg-primary',
  success: 'bg-success',
  warning: 'bg-warning',
  danger: 'bg-danger',
  info: 'bg-info',
  neutral: 'bg-text-muted',
};

const BAND_OPACITY = 0.85;

interface OrderFunnelChartProps {
  /** Ordini approvati nella finestra (insieme B dei KPI). */
  approved: number;
  /** Ordini approvati con almeno una consegna registrata (insieme D). */
  delivered: number;
  /** Ordini approvati con tutte le righe ricevute (insieme C). */
  completed: number;
  className?: string;
}

/**
 * Imbuto degli ordini approvati nella finestra: approvati → con almeno una consegna → completati.
 *
 * Ogni fase è una fascia centrata e indipendente, proporzionale al proprio valore sugli ordini
 * approvati (`value / approvedOrders`): «Con consegna» non si deforma in triangolo quando
 * «Completati» è zero. Una fase a zero resta visibile come traccia neutra tratteggiata. Accanto,
 * i conteggi interi e la percentuale di passaggio reale («degli approvati», «dei consegnati»); se
 * il passo precedente è zero la percentuale è «—», mai `0%`. Con zero approvati non si disegna
 * l'imbuto e lo si dice.
 */
export function OrderFunnelChart({
  approved,
  delivered,
  completed,
  className,
}: OrderFunnelChartProps) {
  const hasData = approved > 0;
  const steps: { label: string; count: number; tone: ChartTone }[] = [
    { label: 'Approvati', count: approved, tone: 'primary' },
    { label: 'Con consegna', count: delivered, tone: 'info' },
    { label: 'Completati', count: completed, tone: 'success' },
  ];
  const ratios = steps.map((step) =>
    hasData ? Math.min(1, Math.max(0, step.count / approved)) : 0,
  );
  const passage: (number | null)[] = [
    hasData ? 1 : null,
    hasData ? delivered / approved : null,
    delivered > 0 ? completed / delivered : null,
  ];

  const passageText = (index: number): string => {
    if (passage[index] === null) {
      return '—';
    }
    if (index === 0) {
      return formatRatio(passage[index]);
    }
    if (index === 1) {
      return `${formatRatio(passage[index])} degli approvati`;
    }
    return `${formatRatio(passage[index])} dei consegnati`;
  };

  const summary = steps
    .map((step, index) => {
      const suffix = index === 0 ? '' : `, ${passageText(index)}`;
      return `${step.label}: ${formatInteger(step.count)}${suffix}`;
    })
    .join('; ');

  return (
    <div className={className}>
      {hasData ? (
        <>
          <div
            role="img"
            aria-label={`Imbuto degli ordini — ${summary}`}
            className="mx-auto max-w-xl"
          >
            <svg
              viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
              className="h-auto w-full"
              aria-hidden="true"
              focusable="false"
            >
              {steps.map((step, index) => {
                const width = ratios[index] * MAX_WIDTH;
                const y = TOP + index * (BAND_HEIGHT + BAND_GAP);
                return (
                  <g key={step.label}>
                    <title>{`${step.label}: ${formatInteger(step.count)}`}</title>
                    {width > 0 ? (
                      <rect
                        x={CENTER - width / 2}
                        y={y}
                        width={width}
                        height={BAND_HEIGHT}
                        rx="6"
                        fillOpacity={BAND_OPACITY}
                        style={{ fill: BAND_FILLS[step.tone] }}
                        className="chart-funnel-band"
                      />
                    ) : (
                      <rect
                        x={CENTER - ZERO_BAND_WIDTH / 2}
                        y={y}
                        width={ZERO_BAND_WIDTH}
                        height={BAND_HEIGHT}
                        rx="6"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="1.5"
                        strokeDasharray="4 3"
                        className="chart-funnel-zero text-text-muted"
                      />
                    )}
                  </g>
                );
              })}
            </svg>
          </div>
          <ul className="mt-3 space-y-1.5 text-xs">
            {steps.map((step, index) => (
              <li key={step.label} className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                <span
                  aria-hidden="true"
                  className={cx('inline-block size-2.5 rounded-sm', DOTS[step.tone])}
                />
                <span className="font-medium text-text">{step.label}</span>
                <span className="text-text-muted tabular-nums">{formatInteger(step.count)}</span>
                <span className="ml-auto text-text-muted tabular-nums">{passageText(index)}</span>
              </li>
            ))}
          </ul>
        </>
      ) : (
        <p className="text-xs text-text-muted">
          Nessun ordine approvato nella finestra: imbuto non applicabile.
        </p>
      )}
    </div>
  );
}
