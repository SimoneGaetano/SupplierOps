import type { SupplierReportResponse } from '../../api/types';
import { cx } from '../../lib/cx';
import { EMPTY_VALUE, formatRatio } from '../../lib/format';

const METRICS = [
  {
    key: 'onTimeDeliveryRate',
    label: 'Puntualità',
    swatchClass: 'bg-success',
    fill: 'var(--so-success)',
  },
  { key: 'fillRate', label: 'Fill rate', swatchClass: 'bg-primary', fill: 'var(--so-primary)' },
  {
    key: 'incidentRate',
    label: 'Tasso incidenti',
    swatchClass: 'bg-warning',
    fill: 'var(--so-warning)',
  },
] as const;

const GROUP_WIDTH = 132;
const PLOT_LEFT = 36;
const PLOT_RIGHT = 12;
const HEIGHT = 248;
const PLOT_TOP = 28;
const PLOT_BOTTOM = 192;
const PLOT_HEIGHT = PLOT_BOTTOM - PLOT_TOP;
const BAR_WIDTH = 18;
const BAR_GAP = 4;
const GRID_VALUES = [0, 0.25, 0.5, 0.75, 1];

interface SupplierMetricsChartProps {
  /** Righe dell'elenco KPI, già nell'ordine scelto (per esempio `sort=supplierName`). */
  rows: SupplierReportResponse[];
  className?: string;
}

/** Nome fornitore su al massimo due righe: la tabella sotto ha sempre il nome completo. */
function wrapSupplierName(name: string): string[] {
  const words = name.split(/\s+/).filter(Boolean);
  const lines: string[] = [];
  let current = '';
  for (const word of words) {
    const next = current ? `${current} ${word}` : word;
    if (next.length > 15 && current) {
      lines.push(current);
      current = word;
    } else {
      current = next;
    }
  }
  if (current) {
    lines.push(current);
  }
  if (lines.length <= 2) {
    return lines;
  }
  return [lines[0], `${lines.slice(1).join(' ').slice(0, 13)}…`];
}

function ratioOf(value: number | null): number | null {
  if (value === null || Number.isNaN(value)) {
    return null;
  }
  return Math.min(1, Math.max(0, value));
}

/**
 * Istogramma comparativo dei tre indicatori per fornitore, in SVG inline: colonne verticali
 * raggruppate su griglia `0%–100%`, con legenda. Le righe restano nell'ordine ricevuto (quello
 * della tabella e di `sort=supplierName`): nessun ordinamento per valore, nessuna classifica.
 * Un valore `null` non diventa una colonna a `0%`: al suo posto c'è una traccia neutra
 * tratteggiata con `—`.
 */
export function SupplierMetricsChart({ rows, className }: SupplierMetricsChartProps) {
  if (rows.length === 0) {
    return null;
  }
  const width = Math.max(640, PLOT_LEFT + rows.length * GROUP_WIDTH + PLOT_RIGHT);
  const plotWidth = width - PLOT_LEFT - PLOT_RIGHT;
  const groupWidth = plotWidth / rows.length;
  const barsWidth = METRICS.length * BAR_WIDTH + (METRICS.length - 1) * BAR_GAP;
  const summary = rows
    .map(
      (row) =>
        `${row.supplierName}: ${METRICS.map(
          (metric) => `${metric.label} ${formatRatio(row.metrics[metric.key].value)}`,
        ).join(', ')}`,
    )
    .join('; ');

  return (
    <div className={className}>
      <ul className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-text-muted">
        {METRICS.map((metric) => (
          <li key={metric.key} className="flex items-center gap-1.5">
            <span
              aria-hidden="true"
              className={cx('inline-block size-2.5 rounded-sm', metric.swatchClass)}
            />
            {metric.label}
          </li>
        ))}
        <li className="flex items-center gap-1.5">
          <span
            aria-hidden="true"
            className="inline-block h-3 w-0 border-l border-dashed border-border"
          />
          Nessun dato ({EMPTY_VALUE})
        </li>
      </ul>
      <div className="mt-3 overflow-x-auto">
        <svg
          viewBox={`0 0 ${width} ${HEIGHT}`}
          style={{ minWidth: `${width}px` }}
          className="block h-auto max-h-64 w-full"
          role="img"
          aria-label={`Confronto indicatori per fornitore — ${summary}`}
          focusable="false"
        >
          {GRID_VALUES.map((value) => {
            const y = PLOT_BOTTOM - value * PLOT_HEIGHT;
            return (
              <g key={value}>
                <line
                  x1={PLOT_LEFT}
                  x2={width - PLOT_RIGHT}
                  y1={y}
                  y2={y}
                  stroke="currentColor"
                  strokeWidth="1"
                  strokeDasharray="3 4"
                  className="chart-grid-line text-border"
                />
                <text
                  x={PLOT_LEFT - 6}
                  y={y + 3}
                  textAnchor="end"
                  className="fill-current text-[10px] text-text-muted"
                >
                  {Math.round(value * 100)}%
                </text>
              </g>
            );
          })}
          {rows.map((row, rowIndex) => {
            const groupStart = PLOT_LEFT + rowIndex * groupWidth;
            const startX = groupStart + (groupWidth - barsWidth) / 2;
            const centerX = groupStart + groupWidth / 2;
            const nameLines = wrapSupplierName(row.supplierName);
            return (
              <g key={row.supplierId}>
                <title>{row.supplierName}</title>
                {METRICS.map((metric, metricIndex) => {
                  const value = row.metrics[metric.key].value;
                  const ratio = ratioOf(value);
                  const x = startX + metricIndex * (BAR_WIDTH + BAR_GAP);
                  const label = `${row.supplierName} — ${metric.label}: ${formatRatio(value)}`;
                  return (
                    <g key={metric.key} className="chart-comparison-group">
                      <title>{label}</title>
                      {ratio === null ? (
                        <>
                          <line
                            x1={x + BAR_WIDTH / 2}
                            x2={x + BAR_WIDTH / 2}
                            y1={PLOT_TOP}
                            y2={PLOT_BOTTOM}
                            stroke="currentColor"
                            strokeWidth="1.5"
                            strokeDasharray="3 3"
                            className="chart-comparison-null-track text-text-muted"
                          />
                          <text
                            x={x + BAR_WIDTH / 2}
                            y={PLOT_TOP - 6}
                            textAnchor="middle"
                            className="fill-current text-[10px] text-text-muted"
                          >
                            {EMPTY_VALUE}
                          </text>
                        </>
                      ) : (
                        <rect
                          x={x}
                          y={PLOT_BOTTOM - ratio * PLOT_HEIGHT}
                          width={BAR_WIDTH}
                          height={Math.max(ratio * PLOT_HEIGHT, ratio === 0 ? 1.5 : 0)}
                          rx="3"
                          style={{ fill: metric.fill }}
                          className="chart-comparison-bar"
                        />
                      )}
                    </g>
                  );
                })}
                {nameLines.map((line, lineIndex) => (
                  <text
                    key={line}
                    x={centerX}
                    y={PLOT_BOTTOM + 20 + lineIndex * 11}
                    textAnchor="middle"
                    className="fill-current text-[10px] text-text-muted"
                  >
                    {line}
                  </text>
                ))}
              </g>
            );
          })}
        </svg>
      </div>
    </div>
  );
}
