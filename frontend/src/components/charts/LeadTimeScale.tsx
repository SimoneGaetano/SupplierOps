import { cx } from '../../lib/cx';
import { formatDays } from '../../lib/format';

import type { CSSProperties } from 'react';

const TICKS = [
  { value: 0, label: '0' },
  { value: 7, label: '7' },
  { value: 14, label: '14' },
  { value: 30, label: '30+' },
];
const MAX_DAYS = 30;
const VIEW_WIDTH = 168;
const VIEW_HEIGHT = 44;
const TRACK_START = 16;
const TRACK_END = 152;
const TRACK_SPAN = TRACK_END - TRACK_START;
const TRACK_Y = 16;

interface LeadTimeScaleProps {
  /** Giorni medi di consegna, oppure `null` quando il denominatore è zero. */
  value: number | null;
  className?: string;
}

/**
 * Scala orizzontale del lead time medio, in SVG inline: tacche `0`, `7`, `14`, `30+` e
 * indicatore sul valore reale (oltre i 30 giorni resta in fondo, perché la scala è «30+»).
 * Con `null` l'indicatore non c'è e il grafico lo dichiara: nessun dato non è zero giorni.
 */
export function LeadTimeScale({ value, className }: LeadTimeScaleProps) {
  const numeric = value === null || Number.isNaN(value) ? null : value;
  const clamped = numeric === null ? null : Math.min(MAX_DAYS, Math.max(0, numeric));
  const markerX = clamped === null ? null : TRACK_START + (clamped / MAX_DAYS) * TRACK_SPAN;
  const description =
    numeric === null
      ? 'Lead time medio: nessun dato nel periodo'
      : `Lead time medio: ${formatDays(numeric)}`;
  const xFor = (days: number) => TRACK_START + (days / MAX_DAYS) * TRACK_SPAN;

  return (
    <div className={cx('w-full', className)} role="img" aria-label={description}>
      <svg
        viewBox={`0 0 ${VIEW_WIDTH} ${VIEW_HEIGHT}`}
        className="h-auto w-full"
        aria-hidden="true"
        focusable="false"
      >
        <line
          x1={TRACK_START}
          y1={TRACK_Y}
          x2={TRACK_END}
          y2={TRACK_Y}
          stroke="currentColor"
          strokeWidth="4"
          className="text-border"
        />
        {TICKS.map((tick) => {
          const x = xFor(tick.value);
          const last = tick.value === MAX_DAYS;
          return (
            <g key={tick.value}>
              <line
                x1={x}
                y1={TRACK_Y - 6}
                x2={x}
                y2={TRACK_Y + 6}
                stroke="currentColor"
                strokeWidth="2"
                className="text-text-muted"
              />
              <text
                x={last ? TRACK_END : x}
                y={TRACK_Y + 22}
                textAnchor={last ? 'end' : 'middle'}
                className="fill-current text-[10px] text-text-muted"
              >
                {tick.label}
              </text>
            </g>
          );
        })}
        {markerX !== null && (
          <g
            className="lead-time-marker"
            style={{ '--lead-start': `${TRACK_START - markerX}px` } as CSSProperties}
          >
            <circle cx={markerX} cy={TRACK_Y} r="6" fill="currentColor" className="text-primary" />
          </g>
        )}
      </svg>
    </div>
  );
}
