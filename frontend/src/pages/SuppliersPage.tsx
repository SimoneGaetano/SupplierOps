import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { listSuppliers } from '../api/endpoints';
import { Pagination } from '../components/Pagination';
import { ProblemAlert } from '../components/ProblemAlert';
import { StatusBadge } from '../components/StatusBadge';
import { formatText } from '../lib/format';
import { useDebouncedValue } from '../lib/useDebouncedValue';

const PAGE_SIZE = 10;

/** Elenco fornitori: filtro `q`, stato attivo/inattivo, ordinamento e paginazione. */
export function SuppliersPage() {
  const [qInput, setQInput] = useState('');
  const q = useDebouncedValue(qInput.trim(), 300);
  const [activeFilter, setActiveFilter] = useState('');
  const [sort, setSort] = useState('name,asc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setPage(0);
  }, [q, activeFilter, sort]);

  const query = useQuery({
    queryKey: ['suppliers', { page, q, activeFilter, sort }],
    queryFn: () =>
      listSuppliers({
        page,
        size: PAGE_SIZE,
        q: q || undefined,
        active: activeFilter === '' ? undefined : activeFilter === 'true',
        sort,
      }),
  });

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Fornitori</h1>
        <p className="text-sm text-slate-500">Anagrafica condivisa, in sola lettura.</p>
      </div>

      <div className="flex flex-wrap gap-3">
        <div>
          <label htmlFor="suppliers-q" className="block text-xs font-medium text-slate-600">
            Cerca per nome o P.IVA
          </label>
          <input
            id="suppliers-q"
            type="search"
            value={qInput}
            onChange={(event) => setQInput(event.target.value)}
            className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          />
        </div>
        <div>
          <label htmlFor="suppliers-active" className="block text-xs font-medium text-slate-600">
            Stato
          </label>
          <select
            id="suppliers-active"
            value={activeFilter}
            onChange={(event) => setActiveFilter(event.target.value)}
            className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          >
            <option value="">Tutti</option>
            <option value="true">Attivi</option>
            <option value="false">Inattivi</option>
          </select>
        </div>
        <div>
          <label htmlFor="suppliers-sort" className="block text-xs font-medium text-slate-600">
            Ordina per
          </label>
          <select
            id="suppliers-sort"
            value={sort}
            onChange={(event) => setSort(event.target.value)}
            className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          >
            <option value="name,asc">Nome (A–Z)</option>
            <option value="name,desc">Nome (Z–A)</option>
            <option value="vatNumber,asc">P.IVA</option>
            <option value="city,asc">Città</option>
          </select>
        </div>
      </div>

      {query.isError && <ProblemAlert error={query.error} />}
      {query.isLoading && <p role="status">Caricamento fornitori…</p>}

      {query.data && (
        <>
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <caption className="sr-only">Elenco fornitori</caption>
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-4 py-2">Nome</th>
                  <th className="px-4 py-2">P.IVA</th>
                  <th className="px-4 py-2">Città</th>
                  <th className="px-4 py-2">Paese</th>
                  <th className="px-4 py-2">Stato</th>
                  <th className="px-4 py-2" />
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {query.data.content.map((supplier) => (
                  <tr key={supplier.id}>
                    <td className="px-4 py-2 font-medium text-slate-800">{supplier.name}</td>
                    <td className="px-4 py-2 text-slate-600">{supplier.vatNumber}</td>
                    <td className="px-4 py-2 text-slate-600">{formatText(supplier.city)}</td>
                    <td className="px-4 py-2 text-slate-600">{formatText(supplier.countryCode)}</td>
                    <td className="px-4 py-2">
                      <StatusBadge active={supplier.active} />
                    </td>
                    <td className="px-4 py-2 text-right">
                      <Link
                        to={`/suppliers/${supplier.id}`}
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
                      Nessun fornitore trovato.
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
