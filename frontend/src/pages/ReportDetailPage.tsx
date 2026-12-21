import { useQuery } from '@tanstack/react-query';
import { Link, useParams, useSearchParams } from 'react-router-dom';

import { getReport } from '../api/endpoints';
import { MetricValue } from '../components/MetricValue';
import { ProblemAlert } from '../components/ProblemAlert';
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
      <div className="space-y-3">
        <Link to="/reports" className="text-sm font-medium text-sky-700 hover:underline">
          ← KPI
        </Link>
        <ProblemAlert error={query.error} />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <p role="status">Caricamento KPI…</p>;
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
      <div>
        <Link to="/reports" className="text-sm font-medium text-sky-700 hover:underline">
          ← KPI
        </Link>
        <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
          {detail.supplierName}
        </h1>
        <p className="mt-1 text-sm text-slate-600">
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

      <section aria-label="Conteggi" className="rounded-xl border border-slate-200 bg-white p-5">
        <h2 className="text-lg font-semibold text-slate-900">Conteggi</h2>
        <dl className="mt-3 grid gap-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
          {countItems.map((item) => (
            <div key={item.label}>
              <dt className="text-xs uppercase tracking-wide text-slate-500">{item.label}</dt>
              <dd className="mt-0.5 text-slate-800">{formatNumber(item.value)}</dd>
            </div>
          ))}
        </dl>

        <h3 className="mt-5 text-sm font-semibold text-slate-800">Incidenti per tipo</h3>
        <ul className="mt-2 grid gap-1 text-sm sm:grid-cols-2 lg:grid-cols-3">
          {Object.entries(counts.incidentsByType).map(([type, count]) => (
            <li key={type} className="flex justify-between gap-3 border-b border-slate-100 py-1">
              <span className="text-slate-600">{INCIDENT_LABELS[type] ?? type}</span>
              <span className="font-medium text-slate-800">{formatNumber(count)}</span>
            </li>
          ))}
        </ul>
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
    <div className="rounded-xl border border-slate-200 bg-white p-4">
      <h2 className="text-xs font-semibold uppercase tracking-wide text-slate-500">{title}</h2>
      <div className="mt-2 text-lg">
        <MetricValue
          kind={kind}
          value={value}
          numerator={numerator}
          denominator={denominator}
          showFraction
        />
      </div>
    </div>
  );
}
