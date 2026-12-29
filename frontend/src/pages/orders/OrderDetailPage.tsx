import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';

import {
  approveOrder,
  cancelOrder,
  createIncident,
  getOrder,
  listOrderDeliveries,
  listOrderIncidents,
  rejectOrder,
  submitOrder,
} from '../../api/endpoints';
import type { IncidentType } from '../../api/types';
import { usePermissions } from '../../auth/usePermissions';
import { HorizontalBar } from '../../components/charts/HorizontalBar';
import { OrderProgressBar } from '../../components/charts/OrderProgressBar';
import { Button, LinkButton } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { DetailItem } from '../../components/ui/DetailItem';
import {
  FulfillmentStatusBadge,
  IncidentStatusBadge,
  OrderStatusBadge,
} from '../../components/ui/DocumentStatusBadge';
import { Field } from '../../components/ui/Field';
import { Select, Textarea } from '../../components/ui/Input';
import { BackLink } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton, TableSkeleton } from '../../components/ui/Skeleton';
import { formatInstant, formatMoney, formatQuantity, formatText } from '../../lib/format';
import { INCIDENT_TYPE, INCIDENT_TYPES } from '../../lib/status';

interface ConfirmState {
  title: string;
  message: string;
  confirmLabel: string;
  cancelLabel?: string;
  run: () => Promise<unknown>;
}

/**
 * Dettaglio di un ordine: snapshot delle righe, totali del server, riferimenti a richiesta e
 * offerta, approvazione e annullamento, consegne registrate e incidenti aperti.
 *
 * «Invia in approvazione» e «Annulla ordine» sono per chi scrive (PROCUREMENT_MANAGER e BUYER);
 * «Approva» e «Rifiuta» (con motivazione obbligatoria) solo per PROCUREMENT_MANAGER. Chi ha creato
 * l'ordine non può approvarlo: l'interfaccia non conosce il creatore (i DTO non lo espongono) e non
 * prova a indovinarlo — il server risponde `409 self_approval_forbidden` e il codice si mostra.
 * L'annullamento di un ordine con consegne risponde `409 order_has_deliveries`. Le consegne si
 * registrano solo su un ordine approvato; gli incidenti si aprono da qui, collegati all'ordine e,
 * se serve, a una consegna.
 */
export function OrderDetailPage() {
  const { orderId = '' } = useParams();
  const navigate = useNavigate();
  const { canWrite, isManager } = usePermissions();
  const queryClient = useQueryClient();
  const [actionError, setActionError] = useState<unknown>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);
  const [pending, setPending] = useState(false);
  const [rejecting, setRejecting] = useState(false);
  const [reason, setReason] = useState('');
  const [reasonError, setReasonError] = useState<string | null>(null);
  const [rejectPending, setRejectPending] = useState(false);
  const [openingIncident, setOpeningIncident] = useState(false);
  const [incidentType, setIncidentType] = useState<IncidentType>('LATE_DELIVERY');
  const [incidentDescription, setIncidentDescription] = useState('');
  const [incidentDeliveryId, setIncidentDeliveryId] = useState('');
  const [incidentError, setIncidentError] = useState<string | null>(null);
  const [incidentServerError, setIncidentServerError] = useState<unknown>(null);
  const [incidentPending, setIncidentPending] = useState(false);

  const query = useQuery({
    queryKey: ['order', orderId],
    queryFn: () => getOrder(orderId),
    enabled: orderId !== '',
  });
  const deliveriesQuery = useQuery({
    queryKey: ['order-deliveries', orderId],
    queryFn: () => listOrderDeliveries(orderId),
    enabled: orderId !== '',
  });
  const incidentsQuery = useQuery({
    queryKey: ['order-incidents', orderId],
    queryFn: () => listOrderIncidents(orderId),
    enabled: orderId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/orders">Ordini</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare l'ordine"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const order = query.data;
  const deliveries = deliveriesQuery.data ?? [];
  const incidents = incidentsQuery.data ?? [];

  const refresh = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['order', order.id] }),
      queryClient.invalidateQueries({ queryKey: ['orders'] }),
      queryClient.invalidateQueries({ queryKey: ['order-deliveries', order.id] }),
      queryClient.invalidateQueries({ queryKey: ['order-incidents', order.id] }),
      queryClient.invalidateQueries({ queryKey: ['rfq', order.rfqId] }),
      queryClient.invalidateQueries({ queryKey: ['rfq-offers', order.rfqId] }),
      queryClient.invalidateQueries({ queryKey: ['offer-comparison', order.rfqId] }),
      queryClient.invalidateQueries({ queryKey: ['offer'] }),
    ]);
  };

  const runConfirm = async () => {
    if (!confirm) {
      return;
    }
    setPending(true);
    setActionError(null);
    try {
      await confirm.run();
      setConfirm(null);
      await refresh();
    } catch (error) {
      setConfirm(null);
      setActionError(error);
    } finally {
      setPending(false);
    }
  };

  const askSubmit = () =>
    setConfirm({
      title: "Inviare l'ordine in approvazione?",
      message:
        "L'ordine passa in attesa di approvazione: da qui può essere approvato o rifiutato da un procurement manager.",
      confirmLabel: 'Invia in approvazione',
      run: () => submitOrder(order.id),
    });
  const askApprove = () =>
    setConfirm({
      title: "Approvare l'ordine?",
      message:
        "L'approvazione è definitiva. Chi ha creato l'ordine non può approvarlo: il server rifiuta l'operazione con self_approval_forbidden.",
      confirmLabel: 'Approva',
      run: () => approveOrder(order.id),
    });
  const askCancel = () =>
    setConfirm({
      title: "Annullare l'ordine?",
      message:
        "L'operazione è definitiva. Se esistono consegne registrate il server rifiuterà l'annullamento con order_has_deliveries.",
      confirmLabel: 'Annulla ordine',
      cancelLabel: 'Non annullare',
      run: () => cancelOrder(order.id),
    });

  const submitReject = async () => {
    const trimmed = reason.trim();
    if (trimmed === '') {
      setReasonError('La motivazione del rifiuto è obbligatoria');
      return;
    }
    setReasonError(null);
    setRejectPending(true);
    setActionError(null);
    try {
      await rejectOrder(order.id, trimmed);
      setRejecting(false);
      setReason('');
      await refresh();
    } catch (error) {
      setActionError(error);
    } finally {
      setRejectPending(false);
    }
  };

  const submitIncident = async () => {
    const trimmed = incidentDescription.trim();
    if (trimmed === '') {
      setIncidentError("La descrizione dell'incidente è obbligatoria");
      return;
    }
    setIncidentError(null);
    setIncidentServerError(null);
    setIncidentPending(true);
    try {
      const created = await createIncident(order.id, {
        type: incidentType,
        description: trimmed,
        deliveryId: incidentDeliveryId === '' ? null : incidentDeliveryId,
        deliveryLineId: null,
      });
      setOpeningIncident(false);
      setIncidentDescription('');
      setIncidentDeliveryId('');
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['order-incidents', order.id] }),
        queryClient.invalidateQueries({ queryKey: ['incidents'] }),
      ]);
      navigate(`/incidents/${created.id}`);
    } catch (error) {
      setIncidentServerError(error);
    } finally {
      setIncidentPending(false);
    }
  };

  const actions: ReactNode[] = [];
  if (canWrite && order.status === 'DRAFT') {
    actions.push(
      <Button key="submit" variant="primary" onClick={askSubmit}>
        Invia in approvazione
      </Button>,
    );
  }
  if (order.status === 'PENDING_APPROVAL' && isManager) {
    actions.push(
      <Button key="approve" variant="primary" onClick={askApprove}>
        Approva
      </Button>,
      <Button key="reject" variant="secondary" onClick={() => setRejecting((open) => !open)}>
        Rifiuta
      </Button>,
    );
  }
  if (canWrite && ['DRAFT', 'PENDING_APPROVAL', 'APPROVED'].includes(order.status)) {
    actions.push(
      <Button key="cancel" variant="secondary" onClick={askCancel}>
        Annulla ordine
      </Button>,
    );
  }
  if (canWrite && order.status === 'APPROVED') {
    actions.push(
      <LinkButton key="delivery" to={`/orders/${order.id}/deliveries/new`} variant="secondary">
        Registra consegna
      </LinkButton>,
    );
  }
  if (canWrite) {
    actions.push(
      <Button
        key="incident"
        variant="secondary"
        onClick={() => setOpeningIncident((open) => !open)}
      >
        Apri incidente
      </Button>,
    );
  }

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/orders">Ordini</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="font-mono text-2xl font-bold tracking-tight text-text">{order.number}</h1>
          <OrderStatusBadge status={order.status} />
          <FulfillmentStatusBadge status={order.fulfillmentStatus} />
        </div>
        <p className="text-sm text-text-muted">Ordine a {order.supplierName}</p>
      </div>

      {actions.length > 0 && <div className="flex flex-wrap items-center gap-2">{actions}</div>}

      {rejecting && (
        <Card className="p-4">
          <form
            onSubmit={(event) => {
              event.preventDefault();
              void submitReject();
            }}
            noValidate
            className="space-y-3"
          >
            <Field
              htmlFor="order-reject-reason"
              label="Motivazione del rifiuto"
              error={reasonError ?? undefined}
            >
              <Textarea
                id="order-reject-reason"
                value={reason}
                onChange={(event) => setReason(event.target.value)}
                aria-invalid={reasonError ? true : undefined}
                aria-describedby={reasonError ? 'order-reject-reason-error' : undefined}
              />
            </Field>
            <div className="flex flex-wrap items-center gap-2">
              <Button type="submit" variant="primary" disabled={rejectPending}>
                {rejectPending ? 'Invio in corso…' : 'Conferma rifiuto'}
              </Button>
              <Button
                variant="secondary"
                onClick={() => {
                  setRejecting(false);
                  setReasonError(null);
                }}
                disabled={rejectPending}
              >
                Annulla
              </Button>
            </div>
          </form>
        </Card>
      )}

      {openingIncident && (
        <Card className="p-4">
          <form
            onSubmit={(event) => {
              event.preventDefault();
              void submitIncident();
            }}
            noValidate
            className="space-y-3"
          >
            <h2 className="text-sm font-semibold text-text">Nuovo incidente</h2>
            <div className="grid gap-3 md:grid-cols-2">
              <Field htmlFor="incident-type" label="Tipo di incidente">
                <Select
                  id="incident-type"
                  value={incidentType}
                  onChange={(event) => setIncidentType(event.target.value as IncidentType)}
                >
                  {INCIDENT_TYPES.map((type) => (
                    <option key={type} value={type}>
                      {INCIDENT_TYPE[type]}
                    </option>
                  ))}
                </Select>
              </Field>
              <Field htmlFor="incident-delivery" label="Consegna contestata (facoltativa)">
                <Select
                  id="incident-delivery"
                  value={incidentDeliveryId}
                  onChange={(event) => setIncidentDeliveryId(event.target.value)}
                >
                  <option value="">Nessuna consegna</option>
                  {deliveries.map((delivery) => (
                    <option key={delivery.id} value={delivery.id}>
                      {formatInstant(delivery.deliveredAt)}
                    </option>
                  ))}
                </Select>
              </Field>
            </div>
            <Field
              htmlFor="incident-description"
              label="Descrizione"
              error={incidentError ?? undefined}
            >
              <Textarea
                id="incident-description"
                value={incidentDescription}
                onChange={(event) => setIncidentDescription(event.target.value)}
                aria-invalid={incidentError ? true : undefined}
                aria-describedby={incidentError ? 'incident-description-error' : undefined}
              />
            </Field>
            {incidentServerError !== null && (
              <ProblemAlert error={incidentServerError} title="Impossibile aprire l'incidente" />
            )}
            <div className="flex flex-wrap items-center gap-2">
              <Button type="submit" variant="primary" disabled={incidentPending}>
                {incidentPending ? 'Apertura in corso…' : 'Conferma apertura'}
              </Button>
              <Button
                variant="secondary"
                onClick={() => {
                  setOpeningIncident(false);
                  setIncidentError(null);
                  setIncidentServerError(null);
                }}
                disabled={incidentPending}
              >
                Annulla
              </Button>
            </div>
          </form>
        </Card>
      )}

      {actionError !== null && (
        <ProblemAlert
          error={actionError}
          title="Operazione non riuscita"
          onRetry={() => {
            setActionError(null);
            void refresh();
          }}
        />
      )}

      <section aria-label="Dati dell'ordine" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Dati dell&apos;ordine</h2>
        <Card className="p-4 sm:p-5">
          <p className="mb-4 flex flex-wrap gap-x-4 gap-y-1 text-sm">
            <Link
              to={`/rfqs/${order.rfqId}`}
              className="font-medium text-primary-ink hover:underline"
            >
              Richiesta {order.rfqNumber}
            </Link>
            <Link
              to={`/offers/${order.offerId}`}
              className="font-medium text-primary-ink hover:underline"
            >
              Offerta selezionata
            </Link>
            <Link
              to={`/suppliers/${order.supplierId}`}
              className="font-medium text-primary-ink hover:underline"
            >
              {order.supplierName}
            </Link>
          </p>
          <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Valuta" value={order.currency} />
            <DetailItem label="Subtotale" value={formatMoney(order.subtotal, order.currency)} />
            <DetailItem label="Totale" value={formatMoney(order.totalAmount, order.currency)} />
            <DetailItem label="Approvato da" value={formatText(order.approvedBy)} />
            <DetailItem label="Approvato il" value={formatInstant(order.approvedAt)} />
            <DetailItem label="Motivazione del rifiuto" value={formatText(order.rejectionReason)} />
            <DetailItem label="Annullato il" value={formatInstant(order.cancelledAt)} />
            <DetailItem label="Creato il" value={formatInstant(order.createdAt)} />
            <DetailItem label="Aggiornato il" value={formatInstant(order.updatedAt)} />
          </dl>
        </Card>
      </section>

      <section aria-label="Righe dell'ordine" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Righe dell&apos;ordine</h2>
        <Card className="p-4">
          <OrderProgressBar status={order.fulfillmentStatus} lines={order.lines} />
        </Card>
        <Card className="overflow-hidden">
          <div className="relative overflow-x-auto">
            <table className="min-w-full text-sm">
              <caption className="sr-only">
                Righe dell&apos;ordine con lo snapshot commerciale
              </caption>
              <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                <tr>
                  <th scope="col" className="px-4 py-3 font-medium">
                    SKU
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Descrizione
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Ordinata
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Ricevuta
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Prezzo unitario
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Totale riga
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Giorni di consegna
                  </th>
                </tr>
              </thead>
              <tbody>
                {order.lines.map((line) => (
                  <tr key={line.id} className="border-t border-border">
                    <td className="px-4 py-3 font-mono text-text-muted">{line.sku}</td>
                    <td className="px-4 py-3 font-medium text-text">
                      {line.description}
                      <span className="block text-xs font-normal text-text-muted">
                        {line.unitOfMeasure}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-text tabular-nums">
                      {formatQuantity(line.quantityOrdered)}
                    </td>
                    <td className="px-4 py-3 text-text tabular-nums">
                      {formatQuantity(line.quantityReceived)}
                      <HorizontalBar
                        compact
                        className="mt-1.5 w-20"
                        label={`${line.description}: quantità ricevuta`}
                        ratio={
                          line.quantityOrdered > 0
                            ? line.quantityReceived / line.quantityOrdered
                            : null
                        }
                        text={`${formatQuantity(line.quantityReceived)} / ${formatQuantity(line.quantityOrdered)}`}
                        tone={
                          line.quantityReceived >= line.quantityOrdered
                            ? 'success'
                            : line.quantityReceived > 0
                              ? 'warning'
                              : 'neutral'
                        }
                      />
                    </td>
                    <td className="px-4 py-3 text-text tabular-nums">
                      {formatMoney(line.unitPrice, order.currency)}
                    </td>
                    <td className="px-4 py-3 text-text tabular-nums">
                      {formatMoney(line.lineTotal, order.currency)}
                    </td>
                    <td className="px-4 py-3 text-text-muted">{line.leadTimeDays} gg</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      </section>

      <section aria-label="Consegne dell'ordine" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Consegne</h2>
        {deliveriesQuery.isError && (
          <ProblemAlert
            error={deliveriesQuery.error}
            title="Impossibile caricare le consegne"
            onRetry={() => void deliveriesQuery.refetch()}
          />
        )}
        {deliveriesQuery.isLoading && <TableSkeleton rows={2} />}
        {deliveriesQuery.data &&
          (deliveries.length === 0 ? (
            <p className="text-sm text-text-muted">
              Nessuna consegna registrata: si registrano solo su un ordine approvato.
            </p>
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Consegne registrate sull&apos;ordine</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Registrata il
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Righe
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Quantità totale
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Nota
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {deliveries.map((delivery) => (
                      <tr key={delivery.id} className="border-t border-border">
                        <td className="px-4 py-3 text-text">
                          {formatInstant(delivery.deliveredAt)}
                        </td>
                        <td className="px-4 py-3 text-text-muted tabular-nums">
                          {delivery.lineCount}
                        </td>
                        <td className="px-4 py-3 text-text tabular-nums">
                          {formatQuantity(delivery.totalQuantity)}
                        </td>
                        <td className="px-4 py-3 text-text-muted">{formatText(delivery.note)}</td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/deliveries/${delivery.id}`}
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
          ))}
      </section>

      <section aria-label="Incidenti dell'ordine" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Incidenti</h2>
        {incidentsQuery.isError && (
          <ProblemAlert
            error={incidentsQuery.error}
            title="Impossibile caricare gli incidenti"
            onRetry={() => void incidentsQuery.refetch()}
          />
        )}
        {incidentsQuery.isLoading && <TableSkeleton rows={2} />}
        {incidentsQuery.data &&
          (incidents.length === 0 ? (
            <p className="text-sm text-text-muted">Nessun incidente su questo ordine.</p>
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Incidenti dell&apos;ordine</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Descrizione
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
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {incidents.map((incident) => (
                      <tr key={incident.id} className="border-t border-border">
                        <td className="max-w-md px-4 py-3 font-medium text-text">
                          {incident.description}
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
          ))}
      </section>

      <ConfirmDialog
        open={confirm !== null}
        title={confirm?.title ?? ''}
        message={confirm?.message ?? ''}
        confirmLabel={confirm?.confirmLabel ?? 'Conferma'}
        cancelLabel={confirm?.cancelLabel}
        pending={pending}
        onConfirm={() => void runConfirm()}
        onClose={() => setConfirm(null)}
      />
    </div>
  );
}
