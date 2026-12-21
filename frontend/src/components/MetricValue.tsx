import { formatDays, formatRatio } from '../lib/format';

interface MetricValueProps {
  kind: 'rate' | 'days';
  value: number | null;
  numerator?: number | string | null;
  denominator?: number | string | null;
  /** Nel dettaglio si mostrano anche numeratore e denominatore, per rifare il conto a mano. */
  showFraction?: boolean;
}

/**
 * Valore di un KPI. Un `null` (denominatore zero) diventa «—», mai zero: l'assenza di dati non è
 * una prestazione nulla.
 */
export function MetricValue({
  kind,
  value,
  numerator,
  denominator,
  showFraction = false,
}: MetricValueProps) {
  const formatted = kind === 'rate' ? formatRatio(value) : formatDays(value);

  return (
    <span className="inline-flex flex-col">
      <span className="font-medium text-slate-800">{formatted}</span>
      {showFraction && numerator !== undefined && denominator !== undefined && (
        <span className="text-xs text-slate-500">
          {numerator ?? '—'} / {denominator ?? '—'}
        </span>
      )}
    </span>
  );
}
