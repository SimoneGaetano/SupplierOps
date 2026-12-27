import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { listReports } from '../api/endpoints';
import { Badge } from '../components/ui/Badge';
import { Card } from '../components/ui/Card';
import { EmptyState } from '../components/ui/EmptyState';
import { Field } from '../components/ui/Field';
import { IconChart } from '../components/ui/icons';
import { Input, Select } from '../components/ui/Input';
import { MetricValue } from '../components/ui/MetricValue';
import { PageHeader } from '../components/ui/PageHeader';
import { Pagination } from '../components/ui/Pagination';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { TableSkeleton } from '../components/ui/Skeleton';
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
    <div className="space-y-6">
      <PageHeader
        title="KPI per fornitore"
        description="Senza date: ultimi 90 giorni (data di business del server)."
        badge={query.data && <Badge tone="neutral">{query.data.totalElements} fornitori</Badge>}
      />

      <Card className="p-4">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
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
      </Card>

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
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">KPI per fornitore</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Fornitore
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Puntualità
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Fill rate
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Lead time medio
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Tasso incidenti
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {query.data.content.map((row) => (
                      <tr
                        key={row.supplierId}
                        className="border-t border-border hover:bg-surface-muted/60"
                      >
                        <td className="px-4 py-3 font-medium text-text">
                          <Link
                            to={detailQuery(row.supplierId)}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {row.supplierName}
                          </Link>
                        </td>
                        <td className="px-4 py-3">
                          <MetricValue kind="rate" value={row.metrics.onTimeDeliveryRate.value} />
                        </td>
                        <td className="px-4 py-3">
                          <MetricValue kind="rate" value={row.metrics.fillRate.value} />
                        </td>
                        <td className="px-4 py-3">
                          <MetricValue kind="days" value={row.metrics.averageLeadTimeDays.value} />
                        </td>
                        <td className="px-4 py-3">
                          <MetricValue kind="rate" value={row.metrics.incidentRate.value} />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={detailQuery(row.supplierId)}
                            className="text-sm font-medium text-primary-ink hover:underline"
                          >
                            Dettaglio
                          </Link>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Card>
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
