import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { listProducts } from '../api/endpoints';
import { Pagination } from '../components/Pagination';
import { ProblemAlert } from '../components/ProblemAlert';
import { StatusBadge } from '../components/StatusBadge';
import { useDebouncedValue } from '../lib/useDebouncedValue';

const PAGE_SIZE = 10;
const UNITS = ['', 'PIECE', 'KG', 'LITRE', 'METRE', 'BOX', 'PACK'];
const selectClass = 'mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm';

/** Catalogo prodotti: filtro `q`, stato, unità di misura, ordinamento e paginazione. */
export function ProductsPage() {
  const [qInput, setQInput] = useState('');
  const q = useDebouncedValue(qInput.trim(), 300);
  const [activeFilter, setActiveFilter] = useState('');
  const [unit, setUnit] = useState('');
  const [sort, setSort] = useState('sku,asc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setPage(0);
  }, [q, activeFilter, unit, sort]);

  const query = useQuery({
    queryKey: ['products', { page, q, activeFilter, unit, sort }],
    queryFn: () =>
      listProducts({
        page,
        size: PAGE_SIZE,
        q: q || undefined,
        active: activeFilter === '' ? undefined : activeFilter === 'true',
        unitOfMeasure: unit || undefined,
        sort,
      }),
  });

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Prodotti</h1>
        <p className="text-sm text-slate-500">Catalogo condiviso, in sola lettura.</p>
      </div>

      <div className="flex flex-wrap gap-3">
        <div>
          <label htmlFor="products-q" className="block text-xs font-medium text-slate-600">
            Cerca per SKU o nome
          </label>
          <input
            id="products-q"
            type="search"
            value={qInput}
            onChange={(event) => setQInput(event.target.value)}
            className={selectClass}
          />
        </div>
        <div>
          <label htmlFor="products-active" className="block text-xs font-medium text-slate-600">
            Stato
          </label>
          <select
            id="products-active"
            value={activeFilter}
            onChange={(event) => setActiveFilter(event.target.value)}
            className={selectClass}
          >
            <option value="">Tutti</option>
            <option value="true">Attivi</option>
            <option value="false">Inattivi</option>
          </select>
        </div>
        <div>
          <label htmlFor="products-unit" className="block text-xs font-medium text-slate-600">
            Unità di misura
          </label>
          <select
            id="products-unit"
            value={unit}
            onChange={(event) => setUnit(event.target.value)}
            className={selectClass}
          >
            {UNITS.map((value) => (
              <option key={value} value={value}>
                {value === '' ? 'Tutte' : value}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label htmlFor="products-sort" className="block text-xs font-medium text-slate-600">
            Ordina per
          </label>
          <select
            id="products-sort"
            value={sort}
            onChange={(event) => setSort(event.target.value)}
            className={selectClass}
          >
            <option value="sku,asc">SKU (A–Z)</option>
            <option value="sku,desc">SKU (Z–A)</option>
            <option value="name,asc">Nome (A–Z)</option>
            <option value="unitOfMeasure,asc">Unità di misura</option>
          </select>
        </div>
      </div>

      {query.isError && <ProblemAlert error={query.error} />}
      {query.isLoading && <p role="status">Caricamento prodotti…</p>}
      {query.data && (
        <>
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <caption className="sr-only">Elenco prodotti</caption>
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-4 py-2">SKU</th>
                  <th className="px-4 py-2">Nome</th>
                  <th className="px-4 py-2">Unità</th>
                  <th className="px-4 py-2">Stato</th>
                  <th className="px-4 py-2" />
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {query.data.content.map((product) => (
                  <tr key={product.id}>
                    <td className="px-4 py-2 font-mono text-slate-700">{product.sku}</td>
                    <td className="px-4 py-2 font-medium text-slate-800">{product.name}</td>
                    <td className="px-4 py-2 text-slate-600">{product.unitOfMeasure}</td>
                    <td className="px-4 py-2">
                      <StatusBadge active={product.active} />
                    </td>
                    <td className="px-4 py-2 text-right">
                      <Link
                        to={`/products/${product.id}`}
                        className="font-medium text-sky-700 hover:underline"
                      >
                        Dettaglio
                      </Link>
                    </td>
                  </tr>
                ))}
                {query.data.content.length === 0 && (
                  <tr>
                    <td colSpan={5} className="px-4 py-6 text-center text-slate-500">
                      Nessun prodotto trovato.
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
