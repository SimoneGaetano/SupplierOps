import type { CSSProperties } from 'react';

import { cx } from '../../lib/cx';
import { formatRatio } from '../../lib/format';
import type { ChartTone } from './HorizontalBar';

const STROKES: Record<ChartTone, string> = {
  primary: 'text-primary',
  success: 'text-success',
  warning: 'text-warning',
  danger: 'text-danger',
  info: 'text-info',
  neutral: 'text-text-muted',
};

interface KpiGaugeProps {
  /** Nome della metrica (per esempio «Puntualità»). */
  label: string;
  /**
   * Valore fra 0 e 1, oppure `null` quando il denominatore è zero: in quel caso il centro
   * dell'anello resta «—» e l'anello non disegna alcun arco (mai `0%`).
   */
  value: number | null;
  tone?: ChartTone;
  /** Nasconde l'etichetta visibile sotto l'anello: il nome è già nel titolo della scheda. */
  hideLabel?: boolean;
  className?: string;
}

/**
 * Indicatore ad anello di una percentuale, in SVG inline.
 *
 * Il cerchio di sfondo usa i token del tema; l'arco colorato è una circonferenza con
 * `pathLength={100}`, così il trattino è direttamente la percentuale (niente calcoli di
 * circonferenza). Il valore è scritto al centro e ripetuto nell'`aria-label`: chi non vede il
 * colore legge lo stesso numero.
 */
export function KpiGauge({
  label,
  value,
  tone = 'primary',
  hideLabel = false,
  className,
}: KpiGaugeProps) {
  const ratio = value === null || Number.isNaN(value) ? null : Math.min(1, Math.max(0, value));
  const text = formatRatio(value);
  const description = ratio === null ? `${label}: nessun dato nel periodo` : `${label}: ${text}`;

  return (
    <div
      className={cx('kpi-gauge flex flex-col items-center gap-1 border-0 outline-none', className)}
      role="img"
      aria-label={description}
    >
      <svg
        viewBox="0 0 150 150"
        className="pointer-events-none size-[150px] border-0 outline-none"
        aria-hidden="true"
        focusable="false"
      >
        <circle
          cx="75"
          cy="75"
          r="60"
          pathLength={100}
          fill="none"
          strokeWidth="12"
          stroke="currentColor"
          strokeDasharray={ratio === null ? '4 8' : undefined}
          className="text-border"
        />
        {ratio !== null && ratio > 0 && (
          <circle
            cx="75"
            cy="75"
            r="60"
            pathLength={100}
            fill="none"
            strokeWidth="12"
            strokeLinecap="round"
            stroke="currentColor"
            className={cx('chart-gauge-arc', STROKES[tone])}
            strokeDasharray={`${ratio * 100} 100`}
            style={{ '--gauge-dash': ratio * 100 } as CSSProperties}
            transform="rotate(-90 75 75)"
          />
        )}
        <text
          x="75"
          y="85"
          textAnchor="middle"
          className="fill-current text-[28px] font-semibold text-text"
        >
          {text}
        </text>
      </svg>
      {!hideLabel && (
        <span className="text-xs font-medium text-text-muted" aria-hidden="true">
          {label}
        </span>
      )}
    </div>
  );
}
