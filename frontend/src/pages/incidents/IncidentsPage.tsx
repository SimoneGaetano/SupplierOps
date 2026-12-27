import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { listIncidents } from '../../api/endpoints';
import type { IncidentStatus, IncidentType } from '../../api/types';
import { Badge } from '../../components/ui/Badge';
import { Card } from '../../components/ui/Card';
import { IncidentStatusBadge } from '../../components/ui/DocumentStatusBadge';
import { EmptyState } from '../../components/ui/EmptyState';
import { Field } from '../../components/ui/Field';
import { IconSearchEmpty } from '../../components/ui/icons';
import { Select } from '../../components/ui/Input';
import { PageHeader } from '../../components/ui/PageHeader';
import { Pagination } from '../../components/ui/Pagination';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { TableSkeleton } from '../../components/ui/Skeleton';
import { formatInstant } from '../../lib/format';
import {
  INCIDENT_STATUS,
  INCIDENT_STATUSES,
  INCIDENT_TYPE,
  INCIDENT_TYPES,
} from '../../lib/status';
import { useDefaultPageSize } from '../../preferences/useUserPreferences';

/**
 * Elenco degli incidenti: filtri per stato e tipo, ordinamento e paginazione.
 *
 * L'API dell'elenco non ha un filtro testuale (accetta `orderId`, `status` e `type`): qui non c'è
 * un campo di ricerca, e i risultati della ricerca globale aprono il dettaglio. Gli incidenti
 * visibili sono quelli degli ordini nell'ambito dell'utente: l'ambito lo applica il server.
 */
export function IncidentsPage() {
  const pageSize = useDefaultPageSize();
  const [statusFilter, setStatusFilter] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [sort, setSort] = useState('openedAt,desc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setPage(0);
  }, [statusFilter, typeFilter, sort, pageSize]);

  const query = useQuery({
    queryKey: ['incidents', { page, statusFilter, typeFilter, sort, pageSize }],
    queryFn: () =>
      listIncidents({
        page,
        size: pageSize,
        sort,
        status: statusFilter === '' ? undefined : (statusFilter as IncidentStatus),
        type: typeFilter === '' ? undefined : (typeFilter as IncidentType),
      }),
  });

  const filtersActive = statusFilter !== '' || typeFilter !== '';
  const resetFilters = () => {
    setStatusFilter('');
    setTypeFilter('');
    setSort('openedAt,desc');
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Incidenti"
        description="Contestazioni collegate agli ordini: si aprono dall'ordine e si chiudono con una nota."
        badge={query.data && <Badge tone="neutral">{query.data.totalElements} totali</Badge>}
      />

      <Card className="p-4">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
          <Field htmlFor="incidents-status" label="Stato">
            <Select
              id="incidents-status"
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value)}
            >
              <option value="">Tutti</option>
              {INCIDENT_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {INCIDENT_STATUS[status].label}
                </option>
              ))}
            </Select>
          </Field>
          <Field htmlFor="incidents-type" label="Tipo">
            <Select
              id="incidents-type"
              value={typeFilter}
              onChange={(event) => setTypeFilter(event.target.value)}
            >
              <option value="">Tutti</option>
              {INCIDENT_TYPES.map((type) => (
                <option key={type} value={type}>
                  {INCIDENT_TYPE[type]}
                </option>
              ))}
            </Select>
          </Field>
          <Field htmlFor="incidents-sort" label="Ordina per">
            <Select
              id="incidents-sort"
              value={sort}
              onChange={(event) => setSort(event.target.value)}
            >
              <option value="openedAt,desc">Più recenti</option>
              <option value="openedAt,asc">Più vecchi</option>
              <option value="resolvedAt,desc">Chiusi di recente</option>
              <option value="status,asc">Stato</option>
              <option value="type,asc">Tipo</option>
            </Select>
          </Field>
        </div>
      </Card>

      {query.isError && (
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare gli incidenti"
          onRetry={() => void query.refetch()}
        />
      )}
      {query.isLoading && <TableSkeleton />}

      {query.data && (
        <>
          {query.data.content.length === 0 ? (
            <EmptyState
              icon={<IconSearchEmpty className="size-8" />}
              title="Nessun incidente trovato"
              description={
                filtersActive
                  ? 'Non ci sono incidenti che corrispondono ai filtri selezionati.'
                  : 'Non ci sono ancora incidenti: si aprono dalla pagina di un ordine.'
              }
              actionLabel={filtersActive ? 'Rimuovi i filtri' : undefined}
              onAction={filtersActive ? resetFilters : undefined}
            />
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Elenco degli incidenti</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Descrizione
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Ordine
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Tipo
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Stato
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Aperto il
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Chiuso il
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {query.data.content.map((incident) => (
                      <tr
                        key={incident.id}
                        className="border-t border-border hover:bg-surface-muted/60"
                      >
                        <td className="max-w-md px-4 py-3 font-medium text-text">
                          <Link
                            to={`/incidents/${incident.id}`}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {incident.description}
                          </Link>
                        </td>
                        <td className="px-4 py-3 font-mono text-text-muted">
                          <Link
                            to={`/orders/${incident.orderId}`}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {incident.orderNumber}
                          </Link>
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {INCIDENT_TYPE[incident.type]}
                        </td>
                        <td className="px-4 py-3">
                          <IncidentStatusBadge status={incident.status} />
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatInstant(incident.openedAt)}
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatInstant(incident.resolvedAt)}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/incidents/${incident.id}`}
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
