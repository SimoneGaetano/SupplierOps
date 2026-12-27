import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';

import { listSuppliers } from '../api/endpoints';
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
import { formatText } from '../lib/format';
import { useDebouncedValue } from '../lib/useDebouncedValue';
import { useDefaultPageSize } from '../preferences/useUserPreferences';

/**
 * Elenco fornitori: filtro `q`, stato attivo/inattivo, ordinamento e paginazione.
 *
 * È il template dell'elenco: intestazione con il totale, filtri in una scheda, risultati in una
 * tabella, skeleton durante il caricamento, stato vuoto con l'azione per togliere i filtri, errore
 * col codice vero e «Riprova». Il filtro `q` arriva anche dall'indirizzo (`/suppliers?q=…`): è lì
 * che porta il «Vedi tutti» della ricerca globale.
 */
export function SuppliersPage() {
  const { canWrite } = usePermissions();
  const pageSize = useDefaultPageSize();
  const [searchParams] = useSearchParams();
  const queryFromUrl = (searchParams.get('q') ?? '').trim();
  const [qInput, setQInput] = useState(queryFromUrl);
  const q = useDebouncedValue(qInput.trim(), 300);
  const [activeFilter, setActiveFilter] = useState('');
  const [sort, setSort] = useState('name,asc');
  const [page, setPage] = useState(0);

  useEffect(() => {
    setQInput(queryFromUrl);
  }, [queryFromUrl]);

  useEffect(() => {
    setPage(0);
  }, [q, activeFilter, sort, pageSize]);

  const query = useQuery({
    queryKey: ['suppliers', { page, q, activeFilter, sort, pageSize }],
    queryFn: () =>
      listSuppliers({
        page,
        size: pageSize,
        q: q || undefined,
        active: activeFilter === '' ? undefined : activeFilter === 'true',
        sort,
      }),
  });

  const filtersActive = q !== '' || activeFilter !== '';
  const resetFilters = () => {
    setQInput('');
    setActiveFilter('');
    setSort('name,asc');
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Fornitori"
        description="Anagrafica condivisa con contatti e stato attivo/inattivo."
        badge={query.data && <Badge tone="neutral">{query.data.totalElements} totali</Badge>}
        actions={
          canWrite && (
            <LinkButton to="/suppliers/new" variant="primary" size="sm">
              <IconPlus className="size-4" />
              Nuovo fornitore
            </LinkButton>
          )
        }
      />

      <Card className="p-4">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
          <Field htmlFor="suppliers-q" label="Cerca per nome o P.IVA" className="md:col-span-2">
            <Input
              id="suppliers-q"
              type="search"
              value={qInput}
              placeholder="Nome, P.IVA…"
              onChange={(event) => setQInput(event.target.value)}
            />
          </Field>
          <Field htmlFor="suppliers-active" label="Stato">
            <Select
              id="suppliers-active"
              value={activeFilter}
              onChange={(event) => setActiveFilter(event.target.value)}
            >
              <option value="">Tutti</option>
              <option value="true">Attivi</option>
              <option value="false">Inattivi</option>
            </Select>
          </Field>
          <Field htmlFor="suppliers-sort" label="Ordina per">
            <Select
              id="suppliers-sort"
              value={sort}
              onChange={(event) => setSort(event.target.value)}
            >
              <option value="name,asc">Nome (A–Z)</option>
              <option value="name,desc">Nome (Z–A)</option>
              <option value="vatNumber,asc">P.IVA</option>
              <option value="city,asc">Città</option>
            </Select>
          </Field>
        </div>
      </Card>

      {query.isError && (
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare i fornitori"
          onRetry={() => void query.refetch()}
        />
      )}
      {query.isLoading && <TableSkeleton />}

      {query.data && (
        <>
          {query.data.content.length === 0 ? (
            <EmptyState
              icon={<IconSearchEmpty className="size-8" />}
              title="Nessun fornitore trovato"
              description={
                filtersActive
                  ? 'Non ci sono fornitori che corrispondono ai filtri selezionati.'
                  : 'Non ci sono ancora fornitori in anagrafica.'
              }
              actionLabel={filtersActive ? 'Rimuovi i filtri' : undefined}
              onAction={resetFilters}
            />
          ) : (
            <Card className="overflow-hidden">
              {/* `relative` = contenitore di posizionamento per i testi `sr-only` della tabella:
                  senza, uscirebbero dal ritaglio orizzontale e allargherebbero la pagina (su
                  schermo stretto compariva una barra di scorrimento in più). */}
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Elenco fornitori</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Nome
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        P.IVA
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Città
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Paese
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
                    {query.data.content.map((supplier) => (
                      <tr
                        key={supplier.id}
                        className="border-t border-border hover:bg-surface-muted/60"
                      >
                        <td className="px-4 py-3 font-medium text-text">
                          <Link
                            to={`/suppliers/${supplier.id}`}
                            className="hover:text-primary-ink hover:underline"
                          >
                            {supplier.name}
                          </Link>
                        </td>
                        <td className="px-4 py-3 text-text-muted">{supplier.vatNumber}</td>
                        <td className="px-4 py-3 text-text-muted">{formatText(supplier.city)}</td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatText(supplier.countryCode)}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge active={supplier.active} />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/suppliers/${supplier.id}`}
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
