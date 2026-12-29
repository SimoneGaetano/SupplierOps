import { formatInteger } from '../../lib/format';

const WIDTH = 420;
const HEIGHT = 210;
const MARGIN = { top: 28, right: 12, bottom: 54, left: 34 };
const PLOT_WIDTH = WIDTH - MARGIN.left - MARGIN.right;
const PLOT_HEIGHT = HEIGHT - MARGIN.top - MARGIN.bottom;
const BASELINE_Y = MARGIN.top + PLOT_HEIGHT;

interface IncidentBreakdownChartProps {
  /** Conteggi per tipo come arrivano dall'API: sempre tutti i tipi, con 0 dove non ce ne sono. */
  counts: Record<string, number>;
  /** Etichette italiane dei tipi (le stesse dei badge degli incidenti). */
  labels: Record<string, string>;
  className?: string;
}

/** Etichetta su due righe al massimo, per stare sotto le colonne senza accavallarsi. */
function wrapLabel(label: string): string[] {
  const words = label.split(/\s+/).filter(Boolean);
  const lines: string[] = [];
  let current = '';
  for (const word of words) {
    const next = current ? `${current} ${word}` : word;
    if (next.length > 14 && current) {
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

/** Barra verticale con solo gli angoli in alto arrotondati; il basso poggia sulla linea dello zero. */
function columnPath(x: number, y: number, width: number, height: number): string {
  const radius = Math.min(6, width / 2, height);
  return [
    `M ${x} ${BASELINE_Y}`,
    `L ${x} ${y + radius}`,
    `Q ${x} ${y} ${x + radius} ${y}`,
    `L ${x + width - radius} ${y}`,
    `Q ${x + width} ${y} ${x + width} ${y + radius}`,
    `L ${x + width} ${BASELINE_Y}`,
    'Z',
  ].join(' ');
}

/**
 * Istogramma verticale degli incidenti per tipo: asse Y a valori interi `0..max`, griglia
 * orizzontale tratteggiata e una colonna per tipo con il conteggio sopra. I conteggi sono
 * interi (mai `1,0`); passando il puntatore la colonna si attenua e il `<title>` dice tipo e
 * numero. Con totale zero restano assi e conteggi a `0`, più la nota che la ripartizione non è
 * applicabile: un'assenza non diventa mai `0%`.
 */
export function IncidentBreakdownChart({ counts, labels, className }: IncidentBreakdownChartProps) {
  const entries = Object.entries(counts).map(([type, count]) => ({
    type,
    label: labels[type] ?? type,
    count: Math.max(0, Math.round(count)),
  }));
  const total = entries.reduce((sum, entry) => sum + entry.count, 0);
  const maxCount = Math.max(1, ...entries.map((entry) => entry.count));
  const ticks = Array.from({ length: maxCount + 1 }, (_, index) => index);
  const groupWidth = PLOT_WIDTH / Math.max(entries.length, 1);
  const barWidth = Math.min(46, groupWidth * 0.55);
  const yFor = (value: number) => MARGIN.top + PLOT_HEIGHT - (value / maxCount) * PLOT_HEIGHT;
  const summary = entries
    .map((entry) => `${entry.label}: ${formatInteger(entry.count)}`)
    .join('; ');

  return (
    <div className={className}>
      <div role="img" aria-label={`Incidenti per tipo — ${summary}`}>
        <svg
          viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
          className="h-auto w-full"
          aria-hidden="true"
          focusable="false"
        >
          {ticks.map((tick) => {
            const y = yFor(tick);
            return (
              <g key={tick}>
                <line
                  x1={MARGIN.left}
                  x2={WIDTH - MARGIN.right}
                  y1={y}
                  y2={y}
                  stroke="currentColor"
                  strokeWidth="1"
                  strokeDasharray="3 4"
                  className="chart-grid-line text-border"
                />
                <text
                  x={MARGIN.left - 6}
                  y={y + 3}
                  textAnchor="end"
                  className="fill-current text-[10px] text-text-muted"
                >
                  {formatInteger(tick)}
                </text>
              </g>
            );
          })}
          {entries.map((entry, index) => {
            const centerX = MARGIN.left + groupWidth * (index + 0.5);
            const x = centerX - barWidth / 2;
            const y = yFor(entry.count);
            const labelLines = wrapLabel(entry.label);
            return (
              <g key={entry.type} className="chart-column-group group">
                <title>{`${entry.label}: ${formatInteger(entry.count)}`}</title>
                {entry.count > 0 && (
                  <path
                    d={columnPath(x, y, barWidth, BASELINE_Y - y)}
                    fill="currentColor"
                    className="chart-column text-warning transition-opacity group-hover:opacity-70"
                  />
                )}
                <text
                  x={centerX}
                  y={entry.count > 0 ? y - 6 : BASELINE_Y - 6}
                  textAnchor="middle"
                  className="fill-current text-[10px] font-medium text-text"
                >
                  {formatInteger(entry.count)}
                </text>
                {labelLines.map((line, lineIndex) => (
                  <text
                    key={line}
                    x={centerX}
                    y={BASELINE_Y + 16 + lineIndex * 11}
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
      {total === 0 && (
        <p className="mt-2 text-xs text-text-muted">
          Nessun incidente nella finestra: ripartizione non applicabile.
        </p>
      )}
    </div>
  );
}
