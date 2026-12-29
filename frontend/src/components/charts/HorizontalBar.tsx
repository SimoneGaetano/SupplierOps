import { cx } from '../../lib/cx';

export type ChartTone = 'primary' | 'success' | 'warning' | 'danger' | 'info' | 'neutral';

const FILLS: Record<ChartTone, string> = {
  primary: 'bg-primary',
  success: 'bg-success',
  warning: 'bg-warning',
  danger: 'bg-danger',
  info: 'bg-info',
  neutral: 'bg-text-muted',
};

interface HorizontalBarProps {
  /** Nome accessibile: il lettore di schermo sente etichetta e valore. */
  label: string;
  /**
   * Valore fra 0 e 1, oppure `null` quando non ci sono dati (denominatore zero). Con `null` la
   * barra resta vuota e il testo è «—»: un'assenza di dati non diventa mai `0%`.
   */
  ratio: number | null;
  /** Testo leggibile del valore (per esempio «—», «80,0%», «3 (60%)»). */
  text: string;
  tone?: ChartTone;
  /** Solo la barra, senza la riga di testo visibile: per le celle delle tabelle. */
  compact?: boolean;
  /** Barra sottile (`h-1.5`): per le celle delle tabelle KPI. */
  thin?: boolean;
  /** Con `null`, al posto della traccia piena mostra una traccia neutra tratteggiata. */
  dashedWhenEmpty?: boolean;
  className?: string;
}

/**
 * Barra orizzontale proporzionale in CSS puro.
 *
 * È il mattone dei grafici di KPI, incidenti e avanzamento: la larghezza del riempimento è la
 * quota fra 0 e 1, il colore arriva dai token del tema (`success`, `warning`, `danger`, `info`,
 * `primary`). L'etichetta e il valore sono sempre scritti accanto alla barra e ripetuti
 * nell'`aria-label`: l'informazione non passa mai dal solo colore o dalla sola lunghezza.
 */
export function HorizontalBar({
  label,
  ratio,
  text,
  tone = 'primary',
  compact = false,
  thin = false,
  dashedWhenEmpty = false,
  className,
}: HorizontalBarProps) {
  const value = ratio === null || Number.isNaN(ratio) ? null : Math.min(1, Math.max(0, ratio));
  const description = value === null ? `${label}: nessun dato` : `${label}: ${text}`;
  const height = thin ? 'h-1.5' : 'h-2';

  const bar = (
    <div
      className={cx(
        'chart-bar-track w-full overflow-hidden rounded-full bg-surface-muted',
        height,
        value === null && dashedWhenEmpty && 'border border-dashed border-border',
      )}
      role="img"
      aria-label={description}
    >
      {value !== null && value > 0 && (
        <div
          className={cx('chart-bar-fill h-full rounded-full', FILLS[tone])}
          style={{ width: `${value * 100}%` }}
        />
      )}
    </div>
  );

  if (compact) {
    return <div className={className}>{bar}</div>;
  }
  return (
    <div className={cx('space-y-1', className)}>
      <div className="flex items-baseline justify-between gap-2 text-xs">
        <span className="text-text-muted">{label}</span>
        <span className="font-medium text-text tabular-nums">{text}</span>
      </div>
      {bar}
    </div>
  );
}
