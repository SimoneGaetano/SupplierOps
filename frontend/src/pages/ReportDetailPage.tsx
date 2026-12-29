import { useQuery } from '@tanstack/react-query';
import { Fragment } from 'react';
import type { CSSProperties } from 'react';
import { useParams, useSearchParams } from 'react-router-dom';

import { getReport } from '../api/endpoints';
import type { ChartTone } from '../components/charts/HorizontalBar';
import { KpiGauge } from '../components/charts/KpiGauge';
import { LeadTimeScale } from '../components/charts/LeadTimeScale';
import { BackLink } from '../components/ui/PageHeader';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { DetailSkeleton } from '../components/ui/Skeleton';
import { cx } from '../lib/cx';
import { formatBusinessDate, formatInteger, formatNumber } from '../lib/format';

const INCIDENT_LABELS: Record<string, string> = {
  LATE_DELIVERY: 'Ritardo',
  SHORT_QUANTITY: 'Quantità mancante',
  DAMAGED_GOODS: 'Merce danneggiata',
  WRONG_ITEM: 'Articolo errato',
  OTHER: 'Altro',
};

/** Dettaglio KPI di un fornitore: metriche con numeratore/denominatore e conteggi che le compongono. */
export function ReportDetailPage() {
  const { supplierId = '' } = useParams();
  const [params] = useSearchParams();
  const from = params.get('from') ?? undefined;
  const to = params.get('to') ?? undefined;

  const query = useQuery({
    queryKey: ['report', supplierId, from, to],
    queryFn: () => getReport(supplierId, from, to),
    enabled: supplierId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/reports">KPI fornitori</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare i KPI del fornitore"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const detail = query.data;
  const metrics = detail.metrics;
  const counts = detail.counts;
  const flowSteps = [
    { label: 'Approvati', count: counts.approvedOrders, color: 'var(--so-primary)' },
    { label: 'Con consegna', count: counts.deliveredOrders, color: 'var(--so-info)' },
    { label: 'Completati', count: counts.completedOrders, color: 'var(--so-text-muted)' },
  ];
  const incidentEntries = Object.keys(INCIDENT_LABELS).map(
    (type) => [type, counts.incidentsByType[type] ?? 0] as const,
  );
  const openIncidentsLabel = counts.openIncidents === 1 ? 'aperto' : 'aperti';
  const onTime = metrics.onTimeDeliveryRate;
  const fillRate = metrics.fillRate;
  const leadTime = metrics.averageLeadTimeDays;
  const incidentRate = metrics.incidentRate;

  return (
    <div className="space-y-[18px]">
      <div className="space-y-1">
        <h1 className="text-[30px] leading-tight font-bold tracking-tight text-text">
          {detail.supplierName}
        </h1>
        <p className="text-[13px] text-text-muted">
          Dal {formatBusinessDate(detail.from)} al {formatBusinessDate(detail.to)}
        </p>
      </div>
      <BackLink to="/reports">KPI fornitori</BackLink>

      <div className="kpi-grid">
        <MetricCard
          title="Puntualità"
          value={onTime.value}
          note={
            onTime.denominator === 0
              ? 'Nessun ordine completato (0 / 0)'
              : fraction(onTime.numerator, onTime.denominator)
          }
          gaugeTone="success"
        />
        <MetricCard
          title="Fill rate"
          value={fillRate.value}
          note={`${formatInteger(fillRate.numerator)} ricevuti su ${formatInteger(fillRate.denominator)} ordinati`}
          gaugeTone="primary"
        />
        <MetricCard
          title="Lead time medio"
          value={leadTime.value}
          note={fraction(leadTime.numerator, leadTime.denominator)}
        />
        <MetricCard
          title="Tasso incidenti"
          value={incidentRate.value}
          note={`${fraction(incidentRate.numerator, incidentRate.denominator)} · più basso è meglio`}
          gaugeTone="warning"
        />
      </div>

      <section aria-label="Flusso ordini">
        <div className="kpi-card">
          <h2 className="text-base font-bold text-text">Flusso ordini</h2>
          <div className="kpi-flow">
            {flowSteps.map((step, index) => (
              <Fragment key={step.label}>
                {index > 0 && <div className="kpi-link" aria-hidden="true" />}
                <div className="kpi-node" style={{ '--node-color': step.color } as CSSProperties}>
                  <b className="block text-[32px] leading-none font-bold text-text tabular-nums">
                    {formatInteger(step.count)}
                  </b>
                  <span className="mt-1 block text-base text-text">{step.label}</span>
                </div>
              </Fragment>
            ))}
          </div>
          <p className="mt-4 text-[13px] text-text-muted">
            {formatInteger(counts.deliveredOrderLines)} righe con consegna
          </p>
        </div>
      </section>

      <section aria-label="Incidenti per tipo">
        <div className="kpi-card">
          <h2 className="text-base font-bold text-text">
            Incidenti per tipo · {formatInteger(counts.openIncidents)} {openIncidentsLabel}
          </h2>
          <ul className="mt-3.5 flex flex-wrap gap-2">
            {incidentEntries.map(([type, count]) => (
              <li
                key={type}
                className={cx(
                  'rounded-lg border px-3 py-1.5 text-[13px]',
                  count > 0
                    ? 'border-warning bg-warning-soft font-bold text-text'
                    : 'border-border text-text-muted',
                )}
              >
                {INCIDENT_LABELS[type] ?? type}:{' '}
                <span className="tabular-nums">{formatInteger(count)}</span>
              </li>
            ))}
          </ul>
        </div>
      </section>
    </div>
  );
}

function fraction(numerator: number, denominator: number) {
  return `${formatInteger(numerator)} / ${formatInteger(denominator)}`;
}

interface MetricCardProps {
  title: string;
  value: number | null;
  note: string;
  /** Presente solo per le metriche che sono un rapporto fra 0 e 1: disegna l'anello. */
  gaugeTone?: ChartTone;
}

function MetricCard({ title, value, note, gaugeTone }: MetricCardProps) {
  return (
    <div className="kpi-card flex flex-col items-center text-center">
      <h2 className="text-base font-bold text-text">{title}</h2>
      {gaugeTone ? (
        <>
          <div className="my-3.5">
            <KpiGauge label={title} value={value} tone={gaugeTone} hideLabel />
          </div>
          <p className="text-[13px] text-text-muted">{note}</p>
        </>
      ) : (
        <>
          <p className="mt-9 mb-6 text-[40px] leading-none font-bold text-text tabular-nums">
            {value === null ? (
              '—'
            ) : (
              <>
                {formatNumber(value)} <small className="text-[13px] font-normal">gg</small>
              </>
            )}
          </p>
          <LeadTimeScale value={value} className="mb-6 px-4" />
          <p className="text-[13px] text-text-muted tabular-nums">{note}</p>
        </>
      )}
    </div>
  );
}
