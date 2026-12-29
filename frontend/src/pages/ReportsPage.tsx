import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { listReports } from '../api/endpoints';
import { EmptyState } from '../components/ui/EmptyState';
import { Field } from '../components/ui/Field';
import { IconChart } from '../components/ui/icons';
import { Input, Select } from '../components/ui/Input';
import { Pagination } from '../components/ui/Pagination';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { TableSkeleton } from '../components/ui/Skeleton';
import { cx } from '../lib/cx';
import { formatDays, formatRatio } from '../lib/format';
import { useDefaultPageSize } from '../preferences/useUserPreferences';

/**
 * Elenco KPI per fornitore: finestra facoltativa, ordinamento per nome, nessuna classifica.
 *
 * Un valore `null` (denominatore zero) si legge come «—», mai come zero; le date di business
 * restano `gg/mm/aaaa` (le mostrano le etichette del filtro e il dettaglio). La dimensione di
 * pagina è quella scelta dall'utente nelle impostazioni.
 */
export function ReportsPage() {
  const pageSize = useDefaultPageSize();
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [sort, setSort] = useState('supplierName,asc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setPage(0);
  }, [from, to, sort, pageSize]);

  const query = useQuery({
    queryKey: ['reports', { page, from, to, sort, pageSize }],
    queryFn: () =>
      listReports({
        page,
        size: pageSize,
        sort,
        from: from || undefined,
        to: to || undefined,
      }),
  });

  const detailQuery = (supplierId: string) => {
    const params = new URLSearchParams();
    if (from) {
      params.set('from', from);
    }
    if (to) {
      params.set('to', to);
    }
    const suffix = params.toString() ? `?${params.toString()}` : '';
    return `/reports/${supplierId}${suffix}`;
  };

  const filtersActive = from !== '' || to !== '';
  const resetFilters = () => {
    setFrom('');
    setTo('');
    setSort('supplierName,asc');
  };

  return (
    <div className="space-y-[18px]">
      <div className="space-y-1">
        <h1 className="text-[30px] leading-tight font-bold tracking-tight text-text">
          KPI per fornitore
        </h1>
        <p className="text-[13px] text-text-muted">
          {filtersActive ? 'Finestra selezionata' : 'Ultimi 90 giorni'}
          {query.data
            ? ` · ${query.data.totalElements} ${query.data.totalElements === 1 ? 'fornitore' : 'fornitori'}`
            : ''}
        </p>
      </div>

      <div className="kpi-card">
        <div className="grid gap-4 md:grid-cols-3">
          <Field htmlFor="reports-from" label="Dal (data di business)">
            <Input
              id="reports-from"
              type="date"
              value={from}
              onChange={(event) => setFrom(event.target.value)}
            />
          </Field>
          <Field htmlFor="reports-to" label="Al (data di business)">
            <Input
              id="reports-to"
              type="date"
              value={to}
              onChange={(event) => setTo(event.target.value)}
            />
          </Field>
          <Field htmlFor="reports-sort" label="Ordina per fornitore">
            <Select
              id="reports-sort"
              value={sort}
              onChange={(event) => setSort(event.target.value)}
            >
              <option value="supplierName,asc">Nome (A–Z)</option>
              <option value="supplierName,desc">Nome (Z–A)</option>
            </Select>
          </Field>
        </div>
      </div>

      {query.isError && (
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare i KPI"
          onRetry={() => void query.refetch()}
        />
      )}
      {query.isLoading && <TableSkeleton />}

      {query.data && (
        <>
          {query.data.content.length === 0 ? (
            <EmptyState
              icon={<IconChart className="size-8" />}
              title="Nessun fornitore con ordini approvati nella finestra"
              description={
                filtersActive
                  ? 'Prova ad allargare la finestra di date.'
                  : 'Gli indicatori compaiono quando ci sono ordini approvati.'
              }
              actionLabel={filtersActive ? 'Rimuovi i filtri' : undefined}
              onAction={resetFilters}
            />
          ) : (
            <div className="space-y-[18px]">
              {query.data.content.map((row) => (
                <Link
                  key={row.supplierId}
                  to={detailQuery(row.supplierId)}
                  aria-label={`Apri KPI di ${row.supplierName}`}
                  className="kpi-card kpi-card-link"
                >
                  <div className="mb-5 flex items-center gap-3">
                    <span
                      aria-hidden="true"
                      className="grid size-[42px] shrink-0 place-items-center rounded-xl bg-primary font-bold text-on-primary"
                    >
                      {initials(row.supplierName)}
                    </span>
                    <h2 className="text-base font-bold break-words text-text">
                      {row.supplierName}
                    </h2>
                  </div>
                  <div className="kpi-row">
                    <RateMetric
                      label="Puntualità"
                      tone="success"
                      value={row.metrics.onTimeDeliveryRate.value}
                      ariaLabel={`${row.supplierName}: puntualità`}
                    />
                    <RateMetric
                      label="Fill rate"
                      tone="primary"
                      value={row.metrics.fillRate.value}
                      ariaLabel={`${row.supplierName}: fill rate`}
                    />
                    <div>
                      <p className="text-[13px] text-text-muted">Lead time medio</p>
                      <p className="mt-1 text-[22px] font-bold text-text tabular-nums">
                        {formatDays(row.metrics.averageLeadTimeDays.value)}
                      </p>
                    </div>
                    <RateMetric
                      label="Tasso incidenti"
                      tone="warning"
                      value={row.metrics.incidentRate.value}
                      ariaLabel={`${row.supplierName}: tasso incidenti`}
                    />
                  </div>
                </Link>
              ))}
            </div>
          )}
          <Pagination
            page={query.data.page}
            totalPages={query.data.totalPages}
            totalElements={query.data.totalElements}
            onChange={setPage}
          />
        </>
      )}
    </div>
  );
}

type RateTone = 'primary' | 'success' | 'warning';

const FILL_TONES: Record<RateTone, string> = {
  primary: 'bg-primary',
  success: 'bg-success',
  warning: 'bg-warning',
};

function initials(name: string) {
  const words = name.trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) {
    return '?';
  }
  if (words.length === 1) {
    return words[0].slice(0, 2).toUpperCase();
  }
  return `${words[0].charAt(0)}${words[1].charAt(0)}`.toUpperCase();
}

interface RateMetricProps {
  label: string;
  value: number | null;
  tone: RateTone;
  ariaLabel: string;
}

function RateMetric({ label, value, tone, ariaLabel }: RateMetricProps) {
  const text = formatRatio(value);
  return (
    <div>
      <p className="text-[13px] text-text-muted">{label}</p>
      <p className="mt-1 mb-2 text-[22px] font-bold text-text tabular-nums">{text}</p>
      <div
        role="img"
        aria-label={value === null ? `${ariaLabel}: nessun dato` : `${ariaLabel}: ${text}`}
        className={cx(
          'kpi-track h-1.5 overflow-hidden rounded-[3px]',
          value === null ? 'kpi-track-empty' : 'bg-border',
        )}
      >
        {value !== null && (
          <div className={cx('kpi-fill', FILL_TONES[tone])} style={{ width: `${value * 100}%` }} />
        )}
      </div>
    </div>
  );
}
