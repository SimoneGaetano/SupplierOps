import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';

import { listOrders } from '../../api/endpoints';
import type { OrderStatus } from '../../api/types';
import { Badge } from '../../components/ui/Badge';
import { Card } from '../../components/ui/Card';
import { FulfillmentStatusBadge, OrderStatusBadge } from '../../components/ui/DocumentStatusBadge';
import { EmptyState } from '../../components/ui/EmptyState';
import { Field } from '../../components/ui/Field';
import { IconSearchEmpty } from '../../components/ui/icons';
import { Input, Select } from '../../components/ui/Input';
import { PageHeader } from '../../components/ui/PageHeader';
import { Pagination } from '../../components/ui/Pagination';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { TableSkeleton } from '../../components/ui/Skeleton';
import { formatInstant, formatMoney } from '../../lib/format';
import { ORDER_STATUS, ORDER_STATUSES } from '../../lib/status';
import { useDebouncedValue } from '../../lib/useDebouncedValue';
import { useDefaultPageSize } from '../../preferences/useUserPreferences';

/**
 * Elenco degli ordini: filtro `q` (numero o fornitore), stato di approvazione, ordinamento e
 * paginazione. Non c'è un pulsante di creazione: un ordine nasce soltanto dall'offerta selezionata
 * di una richiesta (pulsante sulla richiesta, sull'offerta o nel confronto). `q` arriva anche
 * dall'indirizzo (`/orders?q=…`), dove porta il «Vedi tutti gli ordini» della ricerca globale.
 */
export function OrdersPage() {
  const pageSize = useDefaultPageSize();
  const [searchParams] = useSearchParams();
  const queryFromUrl = (searchParams.get('q') ?? '').trim();
  const [qInput, setQInput] = useState(queryFromUrl);
  const q = useDebouncedValue(qInput.trim(), 300);
  const [statusFilter, setStatusFilter] = useState('');
  const [sort, setSort] = useState('createdAt,desc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setQInput(queryFromUrl);
  }, [queryFromUrl]);

  useEffect(() => {
    setPage(0);
  }, [q, statusFilter, sort, pageSize]);

  const query = useQuery({
    queryKey: ['orders', { page, q, statusFilter, sort, pageSize }],
    queryFn: () =>
      listOrders({
        page,
        size: pageSize,
        q: q || undefined,
        status: statusFilter === '' ? undefined : (statusFilter as OrderStatus),
        sort,
      }),
  });

  const filtersActive = q !== '' || statusFilter !== '';
  const resetFilters = () => {
    setQInput('');
    setStatusFilter('');
    setSort('createdAt,desc');
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Ordini"
        description="Ordini d'acquisto nati da un'offerta selezionata: approvazione e adempimento."
        badge={query.data && <Badge tone="neutral">{query.data.totalElements} totali</Badge>}
      />

      <Card className="p-4">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
          <Field htmlFor="orders-q" label="Cerca per numero o fornitore" className="md:col-span-2">
            <Input
              id="orders-q"
              type="search"
              value={qInput}
              placeholder="PO-2026-000001, fornitore…"
              onChange={(event) => setQInput(event.target.value)}
            />
          </Field>
          <Field htmlFor="orders-status" label="Stato">
            <Select
              id="orders-status"
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value)}
            >
              <option value="">Tutti</option>
              {ORDER_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {ORDER_STATUS[status].label}
                </option>
              ))}
            </Select>
          </Field>
          <Field htmlFor="orders-sort" label="Ordina per">
            <Select id="orders-sort" value={sort} onChange={(event) => setSort(event.target.value)}>
              <option value="createdAt,desc">Più recenti</option>
              <option value="createdAt,asc">Più vecchi</option>
              <option value="number,asc">Numero</option>
              <option value="totalAmount,desc">Totale (dal più alto)</option>
            </Select>
          </Field>
        </div>
      </Card>

      {query.isError && (
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare gli ordini"
          onRetry={() => void query.refetch()}
        />
      )}
      {query.isLoading && <TableSkeleton />}

      {query.data && (
        <>
          {query.data.content.length === 0 ? (
            <EmptyState
              icon={<IconSearchEmpty className="size-8" />}
              title="Nessun ordine trovato"
              description={
                filtersActive
                  ? 'Non ci sono ordini che corrispondono ai filtri selezionati.'
                  : "Non ci sono ancora ordini: nascono dall'offerta selezionata di una richiesta."
              }
              actionLabel={filtersActive ? 'Rimuovi i filtri' : undefined}
              onAction={filtersActive ? resetFilters : undefined}
            />
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Elenco degli ordini</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Numero
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Fornitore
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Stato
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Adempimento
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Totale
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Creato il
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {query.data.content.map((order) => (
                      <tr
                        key={order.id}
                        className="border-t border-border hover:bg-surface-muted/60"
                      >
                        <td className="px-4 py-3 font-mono text-text-muted">
                          <Link
                            to={`/orders/${order.id}`}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {order.number}
                          </Link>
                        </td>
                        <td className="px-4 py-3 font-medium text-text">{order.supplierName}</td>
                        <td className="px-4 py-3">
                          <OrderStatusBadge status={order.status} />
                        </td>
                        <td className="px-4 py-3">
                          <FulfillmentStatusBadge status={order.fulfillmentStatus} />
                        </td>
                        <td className="px-4 py-3 text-text tabular-nums">
                          {formatMoney(order.totalAmount, order.currency)}
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatInstant(order.createdAt)}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/orders/${order.id}`}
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
