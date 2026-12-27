import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';
import { Link, useParams } from 'react-router-dom';

import { cancelRfq, closeRfq, getRfq, listRfqOffers, sendRfq } from '../../api/endpoints';
import { usePermissions } from '../../auth/usePermissions';
import { OrderFromOffer } from '../../components/orders/OrderFromOffer';
import { Badge } from '../../components/ui/Badge';
import { Button, LinkButton } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { DetailItem } from '../../components/ui/DetailItem';
import { OfferStatusBadge, RfqStatusBadge } from '../../components/ui/DocumentStatusBadge';
import { EmptyState } from '../../components/ui/EmptyState';
import { IconSearchEmpty } from '../../components/ui/icons';
import { BackLink } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { StatusBadge } from '../../components/ui/StatusBadge';
import {
  formatBusinessDate,
  formatInstant,
  formatMoney,
  formatQuantity,
  formatText,
} from '../../lib/format';

interface ConfirmState {
  title: string;
  message: string;
  confirmLabel: string;
  cancelLabel?: string;
  run: () => Promise<unknown>;
}

/**
 * Dettaglio di una richiesta di offerta: dati, righe, fornitori invitati e offerte ricevute.
 *
 * Le azioni seguono stato e ruolo: in bozza «Modifica», «Invia», «Annulla»; inviata «Registra
 * offerta», «Chiudi», «Annulla»; chiusa «Annulla»; aggiudicata il collegamento all'ordine creato
 * dall'offerta selezionata. VIEWER e ADMIN non vedono pulsanti di scrittura. Le azioni
 * irreversibili chiedono conferma e, dopo ogni azione, le risorse coinvolte vengono rilette dal
 * server (nessun aggiornamento ottimistico). Un errore si mostra col codice vero; il conflitto di
 * versione (`version_conflict`) ha il riquadro con «Ricarica dati».
 */
export function RfqDetailPage() {
  const { rfqId = '' } = useParams();
  const { canWrite } = usePermissions();
  const queryClient = useQueryClient();
  const [actionError, setActionError] = useState<unknown>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);
  const [pending, setPending] = useState(false);

  const rfqQuery = useQuery({
    queryKey: ['rfq', rfqId],
    queryFn: () => getRfq(rfqId),
    enabled: rfqId !== '',
  });
  const offersQuery = useQuery({
    queryKey: ['rfq-offers', rfqId],
    queryFn: () => listRfqOffers(rfqId),
    enabled: rfqId !== '',
  });

  if (rfqQuery.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/rfqs">Richieste di offerta</BackLink>
        <ProblemAlert
          error={rfqQuery.error}
          title="Impossibile caricare la richiesta di offerta"
          onRetry={() => void rfqQuery.refetch()}
        />
      </div>
    );
  }
  if (rfqQuery.isLoading || !rfqQuery.data) {
    return <DetailSkeleton />;
  }

  const rfq = rfqQuery.data;
  const offers = offersQuery.data ?? [];
  const selectedOffer = offers.find((offer) => offer.status === 'SELECTED') ?? null;

  const refresh = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['rfq', rfq.id] }),
      queryClient.invalidateQueries({ queryKey: ['rfq-offers', rfq.id] }),
      queryClient.invalidateQueries({ queryKey: ['offer-comparison', rfq.id] }),
      queryClient.invalidateQueries({ queryKey: ['rfqs'] }),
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

  const askSend = () =>
    setConfirm({
      title: 'Inviare la richiesta di offerta?',
      message:
        "La richiesta diventa Inviata: righe, fornitori invitati e scadenza non si potranno più modificare. La scadenza è obbligatoria per l'invio.",
      confirmLabel: 'Invia',
      run: () => sendRfq(rfq.id),
    });
  const askClose = () =>
    setConfirm({
      title: 'Chiudere la richiesta di offerta?',
      message:
        "Non si accettano più offerte. Un'offerta già ricevuta resta selezionabile anche dopo la chiusura.",
      confirmLabel: 'Chiudi',
      run: () => closeRfq(rfq.id),
    });
  const askCancel = () =>
    setConfirm({
      title: 'Annullare la richiesta di offerta?',
      message:
        'Lo stato diventa Annullata, stato terminale: la richiesta resta leggibile ma non si può più riaprire.',
      confirmLabel: 'Annulla richiesta',
      cancelLabel: 'Non annullare',
      run: () => cancelRfq(rfq.id),
    });

  const actions: ReactNode[] = [];
  if (canWrite && rfq.status === 'DRAFT') {
    actions.push(
      <LinkButton key="edit" to={`/rfqs/${rfq.id}/edit`} variant="secondary">
        Modifica
      </LinkButton>,
      <Button key="send" variant="primary" onClick={askSend}>
        Invia
      </Button>,
      <Button key="cancel" variant="secondary" onClick={askCancel}>
        Annulla
      </Button>,
    );
  }
  if (canWrite && rfq.status === 'SENT') {
    actions.push(
      <LinkButton key="offer" to={`/rfqs/${rfq.id}/offers/new`} variant="primary">
        Registra offerta
      </LinkButton>,
      <Button key="close" variant="secondary" onClick={askClose}>
        Chiudi
      </Button>,
      <Button key="cancel" variant="secondary" onClick={askCancel}>
        Annulla
      </Button>,
    );
  }
  if (canWrite && rfq.status === 'CLOSED') {
    actions.push(
      <Button key="cancel" variant="secondary" onClick={askCancel}>
        Annulla
      </Button>,
    );
  }
  if (rfq.status === 'SENT' || rfq.status === 'CLOSED' || rfq.status === 'AWARDED') {
    actions.push(
      <LinkButton key="compare" to={`/rfqs/${rfq.id}/compare`} variant="secondary">
        Confronta offerte
      </LinkButton>,
    );
  }

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/rfqs">Richieste di offerta</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="font-mono text-2xl font-bold tracking-tight text-text">{rfq.number}</h1>
          <RfqStatusBadge status={rfq.status} />
        </div>
        <p className="text-lg font-medium text-text">{rfq.title}</p>
      </div>

      {actions.length > 0 && <div className="flex flex-wrap items-center gap-2">{actions}</div>}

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

      <section aria-label="Dati della richiesta" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Dati della richiesta</h2>
        <Card className="p-4 sm:p-5">
          <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            <DetailItem
              label="Descrizione"
              value={formatText(rfq.description)}
              className="md:col-span-2 lg:col-span-3"
            />
            <DetailItem label="Scadenza per le offerte" value={formatBusinessDate(rfq.dueDate)} />
            <DetailItem label="Inviata il" value={formatInstant(rfq.sentAt)} />
            <DetailItem label="Chiusa il" value={formatInstant(rfq.closedAt)} />
            <DetailItem label="Annullata il" value={formatInstant(rfq.cancelledAt)} />
            <DetailItem label="Aggiudicata il" value={formatInstant(rfq.awardedAt)} />
            <DetailItem label="Creata il" value={formatInstant(rfq.createdAt)} />
            <DetailItem label="Aggiornata il" value={formatInstant(rfq.updatedAt)} />
          </dl>
        </Card>
      </section>

      <section aria-label="Righe richieste" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Righe richieste</h2>
        {rfq.lines.length === 0 ? (
          <EmptyState
            icon={<IconSearchEmpty className="size-8" />}
            title="Nessuna riga"
            description="La richiesta non ha ancora righe."
          />
        ) : (
          <Card className="overflow-hidden">
            <div className="relative overflow-x-auto">
              <table className="min-w-full text-sm">
                <caption className="sr-only">Righe della richiesta di offerta</caption>
                <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">
                      SKU
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Prodotto
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Unità
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Quantità
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Nota
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {rfq.lines.map((line) => (
                    <tr key={line.id} className="border-t border-border">
                      <td className="px-4 py-3 font-mono text-text-muted">{line.sku}</td>
                      <td className="px-4 py-3 font-medium text-text">{line.productName}</td>
                      <td className="px-4 py-3 text-text-muted">{line.unitOfMeasure}</td>
                      <td className="px-4 py-3 text-text tabular-nums">
                        {formatQuantity(line.quantity)}
                      </td>
                      <td className="px-4 py-3 text-text-muted">{formatText(line.note)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        )}
      </section>

      <section aria-label="Fornitori invitati" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Fornitori invitati</h2>
        {rfq.suppliers.length === 0 ? (
          <EmptyState
            icon={<IconSearchEmpty className="size-8" />}
            title="Nessun fornitore invitato"
            description="I destinatari si scelgono dalla modifica della bozza."
          />
        ) : (
          <Card className="overflow-hidden">
            <div className="relative overflow-x-auto">
              <table className="min-w-full text-sm">
                <caption className="sr-only">Fornitori invitati alla richiesta</caption>
                <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Fornitore
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Stato
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Invitato il
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {rfq.suppliers.map((supplier) => (
                    <tr key={supplier.supplierId} className="border-t border-border">
                      <td className="px-4 py-3 font-medium text-text">
                        <Link
                          to={`/suppliers/${supplier.supplierId}`}
                          className="hover:text-primary-ink hover:underline"
                        >
                          {supplier.supplierName}
                        </Link>
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge active={supplier.active} />
                      </td>
                      <td className="px-4 py-3 text-text-muted">
                        {formatInstant(supplier.invitedAt)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        )}
      </section>

      <section aria-label="Offerte ricevute" className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-sm font-semibold text-text">Offerte ricevute</h2>
          {offers.length > 0 && <Badge tone="neutral">{offers.length} offerte</Badge>}
        </div>

        {selectedOffer && (
          <Card className="p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <p className="text-sm font-semibold text-text">
                  Offerta selezionata: {selectedOffer.supplierName}
                </p>
                <p className="mt-0.5 text-sm text-text-muted">
                  Totale {formatMoney(selectedOffer.total, selectedOffer.currency)}. L&apos;ordine
                  nasce da questa offerta; i totali li calcola il server.
                </p>
              </div>
              <OrderFromOffer offerId={selectedOffer.id} />
            </div>
          </Card>
        )}

        {offersQuery.isError && (
          <ProblemAlert
            error={offersQuery.error}
            title="Impossibile caricare le offerte"
            onRetry={() => void offersQuery.refetch()}
          />
        )}
        {offersQuery.isLoading && <DetailSkeleton />}
        {offersQuery.data &&
          (offers.length === 0 ? (
            <EmptyState
              icon={<IconSearchEmpty className="size-8" />}
              title="Nessuna offerta registrata"
              description={
                rfq.status === 'SENT'
                  ? "Registra l'offerta di un fornitore invitato con «Registra offerta»."
                  : 'Le offerte dei fornitori compaiono qui quando vengono registrate.'
              }
            />
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Offerte ricevute per la richiesta</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Fornitore
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Stato
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Totale
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Scadenza
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Fonte
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {offers.map((offer) => (
                      <tr
                        key={offer.id}
                        className="border-t border-border hover:bg-surface-muted/60"
                      >
                        <td className="px-4 py-3 font-medium text-text">{offer.supplierName}</td>
                        <td className="px-4 py-3">
                          <span className="flex flex-wrap items-center gap-1.5">
                            <OfferStatusBadge status={offer.status} />
                            {offer.expired && <Badge tone="danger">Scaduta</Badge>}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-text tabular-nums">
                          {formatMoney(offer.total, offer.currency)}
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatBusinessDate(offer.validUntil)}
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {offer.source === 'INTAKE' ? (
                            <Badge tone="info">Da documento</Badge>
                          ) : (
                            'Manuale'
                          )}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/offers/${offer.id}`}
                            className="text-sm font-medium text-primary-ink hover:underline"
                          >
                            Dettaglio offerta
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
