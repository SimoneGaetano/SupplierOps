import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';

import {
  getIntakeBridgeStatus,
  listIncidents,
  listOrders,
  listProducts,
  listRfqs,
  listSuppliers,
} from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { usePermissions } from '../auth/usePermissions';
import { LinkButton } from '../components/ui/Button';
import {
  FulfillmentStatusBadge,
  IncidentStatusBadge,
  OrderStatusBadge,
} from '../components/ui/DocumentStatusBadge';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { Skeleton } from '../components/ui/Skeleton';
import { cx } from '../lib/cx';
import { formatBusinessDate, formatInteger, formatMoney } from '../lib/format';
import { INCIDENT_TYPE } from '../lib/status';

const CARD =
  'block min-w-0 rounded-2xl border border-border bg-surface p-[18px] text-inherit no-underline transition-colors';
const CARD_LINK = `${CARD} hover:border-text-muted`;
const ITEM_LINK =
  'flex flex-wrap items-center justify-between gap-3 rounded-[10px] border border-border px-3 py-3 text-inherit no-underline transition-colors hover:border-text-muted';

/** Ripquadro in alto: etichetta, conteggio grande e lineetta colorata solo se c'è qualcosa da fare. */
function SummaryCard({
  label,
  to,
  count,
  loading,
  tone,
}: {
  label: string;
  to: string;
  count: number | undefined;
  loading: boolean;
  tone: string;
}) {
  const hasAction = count !== undefined && count > 0;

  return (
    <Link to={to} className={CARD_LINK}>
      <p className="text-[13px] text-text-muted">{label}</p>
      {loading ? (
        <Skeleton className="mt-1.5 mb-2.5 h-9 w-16" />
      ) : (
        <p className="mt-1.5 mb-2.5 text-[36px] leading-none font-bold text-text tabular-nums">
          {count === undefined ? '—' : formatInteger(count)}
        </p>
      )}
      <div aria-hidden="true" className={cx('h-1 rounded-[2px]', hasAction ? tone : 'bg-border')} />
    </Link>
  );
}

/** Mini-card in basso con un conteggio (fornitori o prodotti attivi). */
function CountCard({
  label,
  to,
  count,
  loading,
}: {
  label: string;
  to: string;
  count: number | undefined;
  loading: boolean;
}) {
  return (
    <Link to={to} className={CARD_LINK}>
      <p className="text-[13px] text-text-muted">{label}</p>
      {loading ? (
        <Skeleton className="mt-1.5 h-7 w-10" />
      ) : (
        <p className="mt-1.5 text-[24px] leading-none font-bold text-text tabular-nums">
          {count === undefined ? '—' : formatInteger(count)}
        </p>
      )}
    </Link>
  );
}

interface PanelProps {
  title: string;
  errorTitle: string;
  loading: boolean;
  error: unknown;
  onRetry: () => void;
  empty: boolean;
  children: ReactNode;
}

/** Riquadro con elenco: skeleton in attesa, ProblemAlert in errore, messaggio se non c'è nulla. */
function Panel({ title, errorTitle, loading, error, onRetry, empty, children }: PanelProps) {
  return (
    <section
      aria-label={title}
      className="min-w-0 rounded-2xl border border-border bg-surface p-[18px]"
    >
      <h2 className="text-base font-bold text-text">{title}</h2>
      {loading ? (
        <div role="status" aria-busy="true" className="mt-2.5 space-y-2.5">
          <span className="sr-only">Caricamento…</span>
          <Skeleton className="h-[52px] rounded-[10px]" />
          <Skeleton className="h-[52px] rounded-[10px]" />
        </div>
      ) : error ? (
        <div className="mt-3">
          <ProblemAlert error={error} title={errorTitle} onRetry={onRetry} />
        </div>
      ) : empty ? (
        <p className="mt-2.5 text-[13px] text-text-muted">Niente da gestire al momento.</p>
      ) : (
        <div className="mt-2.5 space-y-2.5">{children}</div>
      )}
    </section>
  );
}

/**
 * Card «Intake da PDF» in fondo alla Panoramica: compare sempre, per tutti i ruoli.
 * Con il ponte spento resta visibile ma oscurata e non cliccabile.
 */
function IntakeCard() {
  const query = useQuery({
    queryKey: ['intake-bridge'],
    queryFn: getIntakeBridgeStatus,
    staleTime: 60_000,
  });
  const enabled = query.data?.enabled === true;

  if (!enabled) {
    return (
      <div
        aria-disabled="true"
        className="min-w-0 rounded-2xl border border-dashed border-border bg-surface p-[18px] opacity-60"
      >
        <p className="text-[13px] text-text-muted">Intake da PDF</p>
        <p className="mt-2.5 text-base font-bold text-text-muted">Solo in locale · Non attivo</p>
      </div>
    );
  }

  return (
    <Link to="/intake" className={CARD_LINK}>
      <p className="text-[13px] text-text-muted">Intake da PDF</p>
      <p className="mt-1.5 text-[24px] leading-none font-bold text-text">Apri ›</p>
    </Link>
  );
}

/**
 * Panoramica: cosa richiede attenzione oggi.
 *
 * I conteggi e gli elenchi arrivano dalle liste reali (RFQ, ordini, incidenti, anagrafiche) con
 * `size` piccoli: nessun endpoint nuovo e nessuna chiamata extra per gli incidenti, che non hanno
 * il nome del fornitore nel DTO e mostrano numero d'ordine e descrizione.
 */
export function HomePage() {
  const { user } = useAuth();
  const { canWrite, isAdmin } = usePermissions();

  const sentRfqs = useQuery({
    queryKey: ['home', 'rfq-sent'],
    queryFn: () => listRfqs({ page: 0, size: 3, status: 'SENT', sort: 'dueDate,asc' }),
  });
  const pendingOrders = useQuery({
    queryKey: ['home', 'orders-pending'],
    queryFn: () =>
      listOrders({ page: 0, size: 3, status: 'PENDING_APPROVAL', sort: 'createdAt,desc' }),
  });
  const approvedOrders = useQuery({
    queryKey: ['home', 'orders-approved'],
    queryFn: () => listOrders({ page: 0, size: 5, status: 'APPROVED', sort: 'createdAt,desc' }),
  });
  const openIncidents = useQuery({
    queryKey: ['home', 'incidents-open'],
    queryFn: () => listIncidents({ page: 0, size: 3, status: 'OPEN', sort: 'openedAt,desc' }),
  });
  const activeSuppliers = useQuery({
    queryKey: ['home', 'suppliers-active'],
    queryFn: () => listSuppliers({ page: 0, size: 1, active: true, sort: 'name,asc' }),
  });
  const activeProducts = useQuery({
    queryKey: ['home', 'products-active'],
    queryFn: () => listProducts({ page: 0, size: 1, active: true, sort: 'name,asc' }),
  });

  const ordersToManage = [
    ...(pendingOrders.data?.content ?? []),
    ...(approvedOrders.data?.content ?? []),
  ]
    .sort((left, right) => right.createdAt.localeCompare(left.createdAt))
    .slice(0, 3);

  const openIncidentItems = openIncidents.data?.content ?? [];
  const upcomingRfqs = sentRfqs.data?.content ?? [];
  const ordersLoading = pendingOrders.isLoading || approvedOrders.isLoading;
  const ordersError = pendingOrders.error ?? approvedOrders.error;
  const incidentsLoading = openIncidents.isLoading || sentRfqs.isLoading;
  const incidentsError = openIncidents.error ?? sentRfqs.error;

  return (
    <div className="space-y-[18px]">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-[28px] leading-tight font-bold tracking-tight text-text">
            Ciao, {user?.fullName ?? 'utente'}
          </h1>
          <p className="mt-0.5 text-[13px] text-text-muted">Ecco cosa richiede attenzione.</p>
        </div>
        {(isAdmin || canWrite) && (
          <div className="flex flex-wrap items-center gap-2.5">
            {isAdmin && (
              <LinkButton to="/users" variant="secondary">
                Gestione utenti
              </LinkButton>
            )}
            {canWrite && (
              <LinkButton to="/rfqs/new" variant="primary">
                + Nuova richiesta di offerta
              </LinkButton>
            )}
          </div>
        )}
      </header>

      <div className="grid grid-cols-2 gap-3.5 min-[900px]:grid-cols-4">
        <SummaryCard
          label="Richieste inviate"
          to="/rfqs"
          count={sentRfqs.data?.totalElements}
          loading={sentRfqs.isLoading}
          tone="bg-info"
        />
        <SummaryCard
          label="Ordini da approvare"
          to="/orders"
          count={pendingOrders.data?.totalElements}
          loading={pendingOrders.isLoading}
          tone="bg-warning"
        />
        <SummaryCard
          label="Ordini approvati"
          to="/orders"
          count={approvedOrders.data?.totalElements}
          loading={approvedOrders.isLoading}
          tone="bg-success"
        />
        <SummaryCard
          label="Incidenti aperti"
          to="/incidents"
          count={openIncidents.data?.totalElements}
          loading={openIncidents.isLoading}
          tone="bg-primary"
        />
      </div>

      <div className="grid gap-3.5 min-[900px]:grid-cols-2">
        <Panel
          title="Ordini da gestire"
          errorTitle="Impossibile caricare gli ordini da gestire"
          loading={ordersLoading}
          error={ordersError}
          onRetry={() => {
            void pendingOrders.refetch();
            void approvedOrders.refetch();
          }}
          empty={ordersToManage.length === 0}
        >
          {ordersToManage.map((order) => (
            <Link key={order.id} to={`/orders/${order.id}`} className={ITEM_LINK}>
              <div className="min-w-0">
                <p className="font-bold text-text">{order.number}</p>
                <p className="mt-0.5 text-[13px] text-text-muted">{order.supplierName}</p>
              </div>
              <div className="flex flex-wrap items-center gap-x-1.5 gap-y-1">
                <OrderStatusBadge status={order.status} />
                <FulfillmentStatusBadge status={order.fulfillmentStatus} />
                <strong className="text-text tabular-nums">
                  {formatMoney(order.totalAmount, order.currency)}
                </strong>
              </div>
            </Link>
          ))}
        </Panel>

        <Panel
          title="Incidenti aperti e prossime richieste"
          errorTitle="Impossibile caricare incidenti e prossime richieste"
          loading={incidentsLoading}
          error={incidentsError}
          onRetry={() => {
            void openIncidents.refetch();
            void sentRfqs.refetch();
          }}
          empty={openIncidentItems.length === 0 && upcomingRfqs.length === 0}
        >
          {openIncidentItems.map((incident) => (
            <Link key={incident.id} to={`/incidents/${incident.id}`} className={ITEM_LINK}>
              <div className="min-w-0">
                <p className="font-bold text-text">{INCIDENT_TYPE[incident.type]}</p>
                <p className="mt-0.5 text-[13px] break-words text-text-muted">
                  Ordine {incident.orderNumber}
                  {incident.description ? ` · ${incident.description}` : ''}
                </p>
              </div>
              <IncidentStatusBadge status={incident.status} />
            </Link>
          ))}
          {upcomingRfqs.map((rfq) => (
            <Link key={rfq.id} to={`/rfqs/${rfq.id}`} className={ITEM_LINK}>
              <div className="min-w-0">
                <p className="font-bold text-text">{rfq.number}</p>
                <p className="mt-0.5 text-[13px] break-words text-text-muted">{rfq.title}</p>
              </div>
              <p className="text-[13px] text-text-muted">
                {rfq.dueDate ? `Scade il ${formatBusinessDate(rfq.dueDate)}` : 'Senza scadenza'}
              </p>
            </Link>
          ))}
        </Panel>
      </div>

      <div className="grid grid-cols-2 gap-3.5 min-[900px]:grid-cols-4">
        <CountCard
          label="Fornitori attivi"
          to="/suppliers"
          count={activeSuppliers.data?.totalElements}
          loading={activeSuppliers.isLoading}
        />
        <CountCard
          label="Prodotti attivi"
          to="/products"
          count={activeProducts.data?.totalElements}
          loading={activeProducts.isLoading}
        />
        <Link to="/reports" className={CARD_LINK}>
          <p className="text-[13px] text-text-muted">KPI fornitori</p>
          <p className="mt-1.5 text-[24px] leading-none font-bold text-text">Apri ›</p>
        </Link>
        <IntakeCard />
      </div>
    </div>
  );
}
