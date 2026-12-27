import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';
import { Link, useParams } from 'react-router-dom';

import { getOffer, submitOffer, withdrawOffer } from '../../api/endpoints';
import { usePermissions } from '../../auth/usePermissions';
import { OrderFromOffer } from '../../components/orders/OrderFromOffer';
import { Badge } from '../../components/ui/Badge';
import { Button, LinkButton } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { DetailItem } from '../../components/ui/DetailItem';
import { OfferStatusBadge } from '../../components/ui/DocumentStatusBadge';
import { EmptyState } from '../../components/ui/EmptyState';
import { IconSearchEmpty } from '../../components/ui/icons';
import { BackLink } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import {
  formatBusinessDate,
  formatInstant,
  formatMoney,
  formatQuantity,
  formatText,
} from '../../lib/format';
import { OFFER_SOURCE_LABEL } from '../../lib/status';

interface ConfirmState {
  title: string;
  message: string;
  confirmLabel: string;
  cancelLabel?: string;
  run: () => Promise<unknown>;
}

/**
 * Dettaglio di un'offerta: stato, provenienza, righe, totale, validità e scadenza.
 *
 * In bozza e per chi scrive (PROCUREMENT_MANAGER e BUYER) ci sono «Modifica righe», «Presenta» e
 * «Ritira»; una volta presentata l'offerta è una dichiarazione del fornitore e si legge soltanto.
 * Selezionata, mostra il collegamento all'ordine (o il pulsante «Crea ordine», che invia il solo
 * `offerId`: i totali li calcola il server). Un'offerta creata dall'intake si riconosce dalla
 * fonte «Da documento» e dalla chiave di provenienza; resta una bozza come le altre.
 */
export function OfferDetailPage() {
  const { offerId = '' } = useParams();
  const { canWrite } = usePermissions();
  const queryClient = useQueryClient();
  const [actionError, setActionError] = useState<unknown>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);
  const [pending, setPending] = useState(false);

  const query = useQuery({
    queryKey: ['offer', offerId],
    queryFn: () => getOffer(offerId),
    enabled: offerId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/rfqs">Richieste di offerta</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare l'offerta"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const offer = query.data;

  const refresh = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['offer', offer.id] }),
      queryClient.invalidateQueries({ queryKey: ['rfq-offers', offer.rfqId] }),
      queryClient.invalidateQueries({ queryKey: ['offer-comparison', offer.rfqId] }),
      queryClient.invalidateQueries({ queryKey: ['rfq', offer.rfqId] }),
      queryClient.invalidateQueries({ queryKey: ['rfqs'] }),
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
      title: "Presentare l'offerta?",
      message:
        "Dopo la presentazione l'offerta è una dichiarazione del fornitore: non si modifica più. Servono una riga per ogni riga della richiesta e una validità non scaduta.",
      confirmLabel: 'Presenta',
      run: () => submitOffer(offer.id),
    });
  const askWithdraw = () =>
    setConfirm({
      title: "Ritirare l'offerta?",
      message:
        "Lo stato diventa Ritirata e non si torna indietro. Dopo l'aggiudicazione della richiesta il ritiro non è più possibile.",
      confirmLabel: 'Ritira offerta',
      cancelLabel: 'Non ritirare',
      run: () => withdrawOffer(offer.id),
    });

  const actions: ReactNode[] = [];
  if (canWrite && offer.status === 'DRAFT') {
    actions.push(
      <LinkButton key="edit" to={`/offers/${offer.id}/edit`} variant="secondary">
        Modifica righe
      </LinkButton>,
      <Button key="submit" variant="primary" onClick={askSubmit}>
        Presenta
      </Button>,
      <Button key="withdraw" variant="secondary" onClick={askWithdraw}>
        Ritira
      </Button>,
    );
  }

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/rfqs/${offer.rfqId}`}>Richiesta {offer.rfqNumber}</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-text">{offer.supplierName}</h1>
          <OfferStatusBadge status={offer.status} />
          {offer.expired && <Badge tone="danger">Scaduta</Badge>}
          {offer.source === 'INTAKE' && <Badge tone="info">Da documento</Badge>}
        </div>
        <p className="text-sm text-text-muted">
          Offerta per la richiesta{' '}
          <Link
            to={`/rfqs/${offer.rfqId}`}
            className="font-medium text-primary-ink hover:underline"
          >
            {offer.rfqNumber}
          </Link>
          .
        </p>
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

      {offer.status === 'SELECTED' && (
        <Card className="p-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="text-sm font-semibold text-text">Offerta selezionata</p>
              <p className="mt-0.5 text-sm text-text-muted">
                Totale {formatMoney(offer.total, offer.currency)}. L&apos;ordine nasce da questa
                offerta; i totali li calcola il server.
              </p>
            </div>
            <OrderFromOffer offerId={offer.id} />
          </div>
        </Card>
      )}

      <section aria-label="Dati dell'offerta" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Dati dell&apos;offerta</h2>
        <Card className="p-4 sm:p-5">
          <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Fornitore" value={offer.supplierName} />
            <DetailItem label="Valuta" value={offer.currency} />
            <DetailItem label="Totale" value={formatMoney(offer.total, offer.currency)} />
            <DetailItem
              label="Validità"
              value={`${formatBusinessDate(offer.validUntil)}${offer.expired ? ' (scaduta)' : ''}`}
            />
            <DetailItem
              label="Fonte"
              value={`${OFFER_SOURCE_LABEL[offer.source] ?? offer.source}${offer.intakeReference ? ` · ${offer.intakeReference}` : ''}`}
            />
            <DetailItem label="Presentata il" value={formatInstant(offer.submittedAt)} />
            <DetailItem label="Selezionata il" value={formatInstant(offer.selectedAt)} />
            <DetailItem label="Rifiutata il" value={formatInstant(offer.rejectedAt)} />
            <DetailItem label="Ritirata il" value={formatInstant(offer.withdrawnAt)} />
            <DetailItem label="Creata il" value={formatInstant(offer.createdAt)} />
            <DetailItem label="Aggiornata il" value={formatInstant(offer.updatedAt)} />
            <DetailItem
              label="Nota"
              value={formatText(offer.note)}
              className="md:col-span-2 lg:col-span-3"
            />
          </dl>
        </Card>
      </section>

      <section aria-label="Righe dell'offerta" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Righe dell&apos;offerta</h2>
        {offer.lines.length === 0 ? (
          <EmptyState
            icon={<IconSearchEmpty className="size-8" />}
            title="Nessuna riga in questa offerta"
            description={
              offer.status === 'DRAFT' && canWrite
                ? 'Aggiungi prezzi e tempi per ogni riga della richiesta con «Modifica righe».'
                : 'Questa bozza non ha ancora righe quotate.'
            }
            actionLabel={offer.status === 'DRAFT' && canWrite ? 'Modifica righe' : undefined}
            to={offer.status === 'DRAFT' && canWrite ? `/offers/${offer.id}/edit` : undefined}
          />
        ) : (
          <Card className="overflow-hidden">
            <div className="relative overflow-x-auto">
              <table className="min-w-full text-sm">
                <caption className="sr-only">Righe dell&apos;offerta</caption>
                <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">
                      SKU
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Prodotto
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Quantità
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Prezzo unitario
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Totale riga
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Tempi
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Nota
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {offer.lines.map((line) => (
                    <tr key={line.id} className="border-t border-border">
                      <td className="px-4 py-3 font-mono text-text-muted">{line.sku}</td>
                      <td className="px-4 py-3 font-medium text-text">
                        {line.productName}
                        <span className="block text-xs font-normal text-text-muted">
                          {line.unitOfMeasure}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-text tabular-nums">
                        {formatQuantity(line.quantity)}
                      </td>
                      <td className="px-4 py-3 text-text tabular-nums">
                        {formatMoney(line.unitPrice, offer.currency)}
                      </td>
                      <td className="px-4 py-3 text-text tabular-nums">
                        {formatMoney(line.lineTotal, offer.currency)}
                      </td>
                      <td className="px-4 py-3 text-text-muted">{line.leadTimeDays} gg</td>
                      <td className="px-4 py-3 text-text-muted">{formatText(line.note)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        )}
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
