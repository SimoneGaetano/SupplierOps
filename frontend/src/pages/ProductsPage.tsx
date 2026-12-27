import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';

import { listProducts } from '../api/endpoints';
import { usePermissions } from '../auth/usePermissions';
import { Badge } from '../components/ui/Badge';
import { LinkButton } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { EmptyState } from '../components/ui/EmptyState';
import { Field } from '../components/ui/Field';
import { IconPlus, IconSearchEmpty } from '../components/ui/icons';
import { Input, Select } from '../components/ui/Input';
import { PageHeader } from '../components/ui/PageHeader';
import { Pagination } from '../components/ui/Pagination';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { TableSkeleton } from '../components/ui/Skeleton';
import { StatusBadge } from '../components/ui/StatusBadge';
import { useDebouncedValue } from '../lib/useDebouncedValue';
import { useDefaultPageSize } from '../preferences/useUserPreferences';

const UNITS = ['', 'PIECE', 'KG', 'LITRE', 'METRE', 'BOX', 'PACK'];

/**
 * Catalogo prodotti: filtro `q`, stato, unità di misura, ordinamento e paginazione.
 *
 * Stesso template dell'elenco fornitori; `q` arriva anche dall'indirizzo (`/products?q=…`), dove
 * porta il «Vedi tutti i prodotti» della ricerca globale.
 */
export function ProductsPage() {
  const { canWrite } = usePermissions();
  const pageSize = useDefaultPageSize();
  const [searchParams] = useSearchParams();
  const queryFromUrl = (searchParams.get('q') ?? '').trim();
  const [qInput, setQInput] = useState(queryFromUrl);
  const q = useDebouncedValue(qInput.trim(), 300);
  const [activeFilter, setActiveFilter] = useState('');
  const [unit, setUnit] = useState('');
  const [sort, setSort] = useState('sku,asc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setQInput(queryFromUrl);
  }, [queryFromUrl]);

  useEffect(() => {
    setPage(0);
  }, [q, activeFilter, unit, sort, pageSize]);

  const query = useQuery({
    queryKey: ['products', { page, q, activeFilter, unit, sort, pageSize }],
    queryFn: () =>
      listProducts({
        page,
        size: pageSize,
        q: q || undefined,
        active: activeFilter === '' ? undefined : activeFilter === 'true',
        unitOfMeasure: unit || undefined,
        sort,
      }),
  });

  const filtersActive = q !== '' || activeFilter !== '' || unit !== '';
  const resetFilters = () => {
    setQInput('');
    setActiveFilter('');
    setUnit('');
    setSort('sku,asc');
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Prodotti"
        description="Catalogo condiviso con SKU, unità di misura e stato."
        badge={query.data && <Badge tone="neutral">{query.data.totalElements} totali</Badge>}
        actions={
          canWrite && (
            <LinkButton to="/products/new" variant="primary" size="sm">
              <IconPlus className="size-4" />
              Nuovo prodotto
            </LinkButton>
          )
        }
      />

      <Card className="p-4">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-5">
          <Field htmlFor="products-q" label="Cerca per SKU o nome" className="md:col-span-2">
            <Input
              id="products-q"
              type="search"
              value={qInput}
              placeholder="SKU, nome…"
              onChange={(event) => setQInput(event.target.value)}
            />
          </Field>
          <Field htmlFor="products-active" label="Stato">
            <Select
              id="products-active"
              value={activeFilter}
              onChange={(event) => setActiveFilter(event.target.value)}
            >
              <option value="">Tutti</option>
              <option value="true">Attivi</option>
              <option value="false">Inattivi</option>
            </Select>
          </Field>
          <Field htmlFor="products-unit" label="Unità di misura">
            <Select
              id="products-unit"
              value={unit}
              onChange={(event) => setUnit(event.target.value)}
            >
              {UNITS.map((value) => (
                <option key={value} value={value}>
                  {value === '' ? 'Tutte' : value}
                </option>
              ))}
            </Select>
          </Field>
          <Field htmlFor="products-sort" label="Ordina per">
            <Select
              id="products-sort"
              value={sort}
              onChange={(event) => setSort(event.target.value)}
            >
              <option value="sku,asc">SKU (A–Z)</option>
              <option value="sku,desc">SKU (Z–A)</option>
              <option value="name,asc">Nome (A–Z)</option>
              <option value="unitOfMeasure,asc">Unità di misura</option>
            </Select>
          </Field>
        </div>
      </Card>

      {query.isError && (
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare i prodotti"
          onRetry={() => void query.refetch()}
        />
      )}
      {query.isLoading && <TableSkeleton />}
      {query.data && (
        <>
          {query.data.content.length === 0 ? (
            <EmptyState
              icon={<IconSearchEmpty className="size-8" />}
              title="Nessun prodotto trovato"
              description={
                filtersActive
                  ? 'Non ci sono prodotti che corrispondono ai filtri selezionati.'
                  : 'Non ci sono ancora prodotti in catalogo.'
              }
              actionLabel={filtersActive ? 'Rimuovi i filtri' : undefined}
              onAction={resetFilters}
            />
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Elenco prodotti</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        SKU
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Nome
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Unità
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Stato
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {query.data.content.map((product) => (
                      <tr
                        key={product.id}
                        className="border-t border-border hover:bg-surface-muted/60"
                      >
                        <td className="px-4 py-3 font-mono text-text-muted">{product.sku}</td>
                        <td className="px-4 py-3 font-medium text-text">
                          <Link
                            to={`/products/${product.id}`}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {product.name}
                          </Link>
                        </td>
                        <td className="px-4 py-3 text-text-muted">{product.unitOfMeasure}</td>
                        <td className="px-4 py-3">
                          <StatusBadge active={product.active} />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/products/${product.id}`}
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
