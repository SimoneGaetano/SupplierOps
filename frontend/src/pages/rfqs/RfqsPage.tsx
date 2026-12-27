import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';

import { listRfqs } from '../../api/endpoints';
import type { RfqStatus } from '../../api/types';
import { usePermissions } from '../../auth/usePermissions';
import { Badge } from '../../components/ui/Badge';
import { LinkButton } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { RfqStatusBadge } from '../../components/ui/DocumentStatusBadge';
import { EmptyState } from '../../components/ui/EmptyState';
import { Field } from '../../components/ui/Field';
import { IconSearchEmpty } from '../../components/ui/icons';
import { Input, Select } from '../../components/ui/Input';
import { PageHeader } from '../../components/ui/PageHeader';
import { Pagination } from '../../components/ui/Pagination';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { TableSkeleton } from '../../components/ui/Skeleton';
import { formatBusinessDate, formatInstant } from '../../lib/format';
import { RFQ_STATUS, RFQ_STATUSES } from '../../lib/status';
import { useDebouncedValue } from '../../lib/useDebouncedValue';
import { useDefaultPageSize } from '../../preferences/useUserPreferences';

/**
 * Elenco delle richieste di offerta: filtro `q` (numero o titolo), stato, ordinamento e
 * paginazione. Stesso template degli altri elenchi: skeleton, vuoto con «Rimuovi i filtri», errore
 * col codice vero e «Riprova». Il pulsante di creazione compare solo a PROCUREMENT_MANAGER e BUYER
 * (VIEWER e ADMIN leggono). Il filtro `q` arriva anche dall'indirizzo (`/rfqs?q=…`), dove porta il
 * «Vedi tutte le richieste» della ricerca globale.
 */
export function RfqsPage() {
  const { canWrite } = usePermissions();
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
    queryKey: ['rfqs', { page, q, statusFilter, sort, pageSize }],
    queryFn: () =>
      listRfqs({
        page,
        size: pageSize,
        q: q || undefined,
        status: statusFilter === '' ? undefined : (statusFilter as RfqStatus),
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
        title="Richieste di offerta"
        description="Dalla bozza all'aggiudicazione: righe richieste, fornitori invitati e offerte ricevute."
        badge={query.data && <Badge tone="neutral">{query.data.totalElements} totali</Badge>}
        actions={
          canWrite && (
            <LinkButton to="/rfqs/new" variant="primary">
              Nuova richiesta di offerta
            </LinkButton>
          )
        }
      />

      <Card className="p-4">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
          <Field htmlFor="rfqs-q" label="Cerca per numero o titolo" className="md:col-span-2">
            <Input
              id="rfqs-q"
              type="search"
              value={qInput}
              placeholder="RFQ-2026-000001, titolo…"
              onChange={(event) => setQInput(event.target.value)}
            />
          </Field>
          <Field htmlFor="rfqs-status" label="Stato">
            <Select
              id="rfqs-status"
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value)}
            >
              <option value="">Tutti</option>
              {RFQ_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {RFQ_STATUS[status].label}
                </option>
              ))}
            </Select>
          </Field>
          <Field htmlFor="rfqs-sort" label="Ordina per">
            <Select id="rfqs-sort" value={sort} onChange={(event) => setSort(event.target.value)}>
              <option value="createdAt,desc">Più recenti</option>
              <option value="createdAt,asc">Più vecchie</option>
              <option value="number,asc">Numero</option>
              <option value="title,asc">Titolo (A–Z)</option>
              <option value="dueDate,asc">Scadenza</option>
            </Select>
          </Field>
        </div>
      </Card>

      {query.isError && (
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare le richieste di offerta"
          onRetry={() => void query.refetch()}
        />
      )}
      {query.isLoading && <TableSkeleton />}

      {query.data && (
        <>
          {query.data.content.length === 0 ? (
            <EmptyState
              icon={<IconSearchEmpty className="size-8" />}
              title="Nessuna richiesta di offerta trovata"
              description={
                filtersActive
                  ? 'Non ci sono richieste che corrispondono ai filtri selezionati.'
                  : 'Non ci sono ancora richieste di offerta.'
              }
              actionLabel={
                filtersActive
                  ? 'Rimuovi i filtri'
                  : canWrite
                    ? 'Nuova richiesta di offerta'
                    : undefined
              }
              onAction={filtersActive ? resetFilters : undefined}
              to={!filtersActive && canWrite ? '/rfqs/new' : undefined}
            />
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Elenco delle richieste di offerta</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Numero
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Titolo
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Stato
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Scadenza
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Creata il
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {query.data.content.map((rfq) => (
                      <tr key={rfq.id} className="border-t border-border hover:bg-surface-muted/60">
                        <td className="px-4 py-3 font-mono text-text-muted">
                          <Link
                            to={`/rfqs/${rfq.id}`}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {rfq.number}
                          </Link>
                        </td>
                        <td className="px-4 py-3 font-medium text-text">
                          <Link
                            to={`/rfqs/${rfq.id}`}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {rfq.title}
                          </Link>
                        </td>
                        <td className="px-4 py-3">
                          <RfqStatusBadge status={rfq.status} />
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatBusinessDate(rfq.dueDate)}
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatInstant(rfq.createdAt)}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/rfqs/${rfq.id}`}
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
