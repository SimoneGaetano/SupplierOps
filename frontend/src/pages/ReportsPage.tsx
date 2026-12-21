import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { listReports } from '../api/endpoints';
import { MetricValue } from '../components/MetricValue';
import { Pagination } from '../components/Pagination';
import { ProblemAlert } from '../components/ProblemAlert';

const PAGE_SIZE = 10;

/** Elenco KPI per fornitore: finestra facoltativa, ordinamento per nome, nessuna classifica. */
export function ReportsPage() {
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [sort, setSort] = useState('supplierName,asc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setPage(0);
  }, [from, to, sort]);

  const query = useQuery({
    queryKey: ['reports', { page, from, to, sort }],
    queryFn: () =>
      listReports({
        page,
        size: PAGE_SIZE,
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

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">KPI per fornitore</h1>
        <p className="text-sm text-slate-500">
          Senza date: ultimi 90 giorni (data di business del server).
        </p>
      </div>

      <div className="flex flex-wrap gap-3">
        <div>
          <label htmlFor="reports-from" className="block text-xs font-medium text-slate-600">
            Dal (data di business)
          </label>
          <input
            id="reports-from"
            type="date"
            value={from}
            onChange={(event) => setFrom(event.target.value)}
            className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          />
        </div>
        <div>
          <label htmlFor="reports-to" className="block text-xs font-medium text-slate-600">
            Al (data di business)
          </label>
          <input
            id="reports-to"
            type="date"
            value={to}
            onChange={(event) => setTo(event.target.value)}
            className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          />
        </div>
        <div>
          <label htmlFor="reports-sort" className="block text-xs font-medium text-slate-600">
            Ordina per fornitore
          </label>
          <select
            id="reports-sort"
            value={sort}
            onChange={(event) => setSort(event.target.value)}
            className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          >
            <option value="supplierName,asc">Nome (A–Z)</option>
            <option value="supplierName,desc">Nome (Z–A)</option>
          </select>
        </div>
      </div>

      {query.isError && <ProblemAlert error={query.error} />}
      {query.isLoading && <p role="status">Caricamento KPI…</p>}

      {query.data && (
        <>
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <caption className="sr-only">KPI per fornitore</caption>
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-4 py-2">Fornitore</th>
                  <th className="px-4 py-2">Puntualità</th>
                  <th className="px-4 py-2">Fill rate</th>
                  <th className="px-4 py-2">Lead time medio</th>
                  <th className="px-4 py-2">Tasso incidenti</th>
                  <th className="px-4 py-2" />
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {query.data.content.map((row) => (
                  <tr key={row.supplierId}>
                    <td className="px-4 py-2 font-medium text-slate-800">{row.supplierName}</td>
                    <td className="px-4 py-2">
                      <MetricValue kind="rate" value={row.metrics.onTimeDeliveryRate.value} />
                    </td>
                    <td className="px-4 py-2">
                      <MetricValue kind="rate" value={row.metrics.fillRate.value} />
                    </td>
                    <td className="px-4 py-2">
                      <MetricValue kind="days" value={row.metrics.averageLeadTimeDays.value} />
                    </td>
                    <td className="px-4 py-2">
                      <MetricValue kind="rate" value={row.metrics.incidentRate.value} />
                    </td>
                    <td className="px-4 py-2 text-right">
                      <Link
                        to={detailQuery(row.supplierId)}
                        className="font-medium text-sky-700 hover:underline"
                      >
                        Dettaglio
                      </Link>
                    </td>
                  </tr>
                ))}
                {query.data.content.length === 0 && (
                  <tr>
                    <td colSpan={6} className="px-4 py-6 text-center text-slate-500">
                      Nessun fornitore con ordini approvati nella finestra.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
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
