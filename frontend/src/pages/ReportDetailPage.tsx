import { useQuery } from '@tanstack/react-query';
import { useParams, useSearchParams } from 'react-router-dom';

import { getReport } from '../api/endpoints';
import { Card, CardHeader } from '../components/ui/Card';
import { DetailItem } from '../components/ui/DetailItem';
import { MetricValue } from '../components/ui/MetricValue';
import { BackLink } from '../components/ui/PageHeader';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { DetailSkeleton } from '../components/ui/Skeleton';
import { formatBusinessDate, formatNumber } from '../lib/format';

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
  const countItems: { label: string; value: number }[] = [
    { label: 'Ordini approvati', value: counts.approvedOrders },
    { label: 'Ordini completati', value: counts.completedOrders },
    { label: 'Ordini con consegna', value: counts.deliveredOrders },
    { label: 'Righe con consegna', value: counts.deliveredOrderLines },
    { label: 'Incidenti aperti', value: counts.openIncidents },
  ];

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/reports">KPI fornitori</BackLink>
        <h1 className="text-2xl font-bold tracking-tight text-text">{detail.supplierName}</h1>
        <p className="text-sm text-text-muted">
          Finestra sulle date di approvazione: dal {formatBusinessDate(detail.from)} al{' '}
          {formatBusinessDate(detail.to)}.
        </p>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <MetricCard
          title="Puntualità"
          kind="rate"
          value={metrics.onTimeDeliveryRate.value}
          numerator={metrics.onTimeDeliveryRate.numerator}
          denominator={metrics.onTimeDeliveryRate.denominator}
        />
        <MetricCard
          title="Fill rate"
          kind="rate"
          value={metrics.fillRate.value}
          numerator={formatNumber(metrics.fillRate.numerator)}
          denominator={formatNumber(metrics.fillRate.denominator)}
        />
        <MetricCard
          title="Lead time medio"
          kind="days"
          value={metrics.averageLeadTimeDays.value}
          numerator={metrics.averageLeadTimeDays.numerator}
          denominator={metrics.averageLeadTimeDays.denominator}
        />
        <MetricCard
          title="Tasso incidenti"
          kind="rate"
          value={metrics.incidentRate.value}
          numerator={metrics.incidentRate.numerator}
          denominator={metrics.incidentRate.denominator}
        />
      </div>

      <section aria-label="Conteggi">
        <Card className="p-4 sm:p-5">
          <CardHeader title="Conteggi" description="I numeri che compongono gli indicatori." />
          <dl className="mt-4 grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            {countItems.map((item) => (
              <DetailItem key={item.label} label={item.label} value={formatNumber(item.value)} />
            ))}
          </dl>

          <h3 className="mt-6 text-sm font-semibold text-text">Incidenti per tipo</h3>
          <ul className="mt-2 grid gap-1 text-sm md:grid-cols-2 lg:grid-cols-3">
            {Object.entries(counts.incidentsByType).map(([type, count]) => (
              <li key={type} className="flex justify-between gap-3 border-b border-border py-1">
                <span className="text-text-muted">{INCIDENT_LABELS[type] ?? type}</span>
                <span className="font-medium text-text tabular-nums">{formatNumber(count)}</span>
              </li>
            ))}
          </ul>
        </Card>
      </section>
    </div>
  );
}

interface MetricCardProps {
  title: string;
  kind: 'rate' | 'days';
  value: number | null;
  numerator: number | string;
  denominator: number | string;
}

function MetricCard({ title, kind, value, numerator, denominator }: MetricCardProps) {
  return (
    <Card className="p-4">
      <h2 className="text-xs font-semibold tracking-wide text-text-muted uppercase">{title}</h2>
      <div className="mt-2 text-lg">
        <MetricValue
          kind={kind}
          value={value}
          numerator={numerator}
          denominator={denominator}
          showFraction
        />
      </div>
    </Card>
  );
}
