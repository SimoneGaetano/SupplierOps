import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useParams } from 'react-router-dom';

import { getOfferComparison, getRfq, selectOffer } from '../../api/endpoints';
import type { ComparisonOffer } from '../../api/types';
import { usePermissions } from '../../auth/usePermissions';
import { OrderFromOffer } from '../../components/orders/OrderFromOffer';
import { Badge } from '../../components/ui/Badge';
import { Button } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { OfferStatusBadge } from '../../components/ui/DocumentStatusBadge';
import { EmptyState } from '../../components/ui/EmptyState';
import { IconChart } from '../../components/ui/icons';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { EMPTY_VALUE, formatBusinessDate, formatMoney, formatQuantity } from '../../lib/format';

/**
 * Confronto neutro delle offerte di una richiesta: una matrice righe della richiesta × offerte.
 *
 * L'API ordina le offerte per nome del fornitore e non esprime classifiche: qui non si ordinano
 * per prezzo e non si evidenzia un "migliore". La selezione (solo PROCUREMENT_MANAGER e BUYER)
 * chiede conferma ed è definitiva: la richiesta passa ad Aggiudicata, l'offerta a Selezionata, le
 * altre presentate a Rifiutate. Le offerte scadute o non presentate non offrono l'azione.
 */
export function RfqComparePage() {
  const { rfqId = '' } = useParams();
  const { canWrite } = usePermissions();
  const queryClient = useQueryClient();
  const [offerToSelect, setOfferToSelect] = useState<string | null>(null);
  const [actionError, setActionError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);

  const rfqQuery = useQuery({
    queryKey: ['rfq', rfqId],
    queryFn: () => getRfq(rfqId),
    enabled: rfqId !== '',
  });
  const comparisonQuery = useQuery({
    queryKey: ['offer-comparison', rfqId],
    queryFn: () => getOfferComparison(rfqId),
    enabled: rfqId !== '',
  });

  const loadError = rfqQuery.error ?? comparisonQuery.error;
  if (loadError) {
    return (
      <div className="space-y-4">
        <BackLink to={`/rfqs/${rfqId}`}>Richiesta di offerta</BackLink>
        <ProblemAlert
          error={loadError}
          title="Impossibile caricare il confronto"
          onRetry={() => {
            void rfqQuery.refetch();
            void comparisonQuery.refetch();
          }}
        />
      </div>
    );
  }
  if (rfqQuery.isLoading || comparisonQuery.isLoading || !rfqQuery.data || !comparisonQuery.data) {
    return <DetailSkeleton />;
  }

  const rfq = rfqQuery.data;
  const comparison = comparisonQuery.data;
  const selectedOffer = comparison.offers.find((offer) => offer.status === 'SELECTED') ?? null;
  const candidate = comparison.offers.find((offer) => offer.offerId === offerToSelect) ?? null;

  const isSelectable = (offer: ComparisonOffer) =>
    canWrite &&
    offer.status === 'SUBMITTED' &&
    !offer.expired &&
    (rfq.status === 'SENT' || rfq.status === 'CLOSED');

  const confirmSelection = async () => {
    if (!offerToSelect) {
      return;
    }
    setPending(true);
    setActionError(null);
    try {
      await selectOffer(rfq.id, offerToSelect);
      setOfferToSelect(null);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['rfq', rfq.id] }),
        queryClient.invalidateQueries({ queryKey: ['rfq-offers', rfq.id] }),
        queryClient.invalidateQueries({ queryKey: ['offer-comparison', rfq.id] }),
        queryClient.invalidateQueries({ queryKey: ['offer'] }),
        queryClient.invalidateQueries({ queryKey: ['rfqs'] }),
      ]);
    } catch (error) {
      setOfferToSelect(null);
      setActionError(error);
    } finally {
      setPending(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/rfqs/${rfq.id}`}>{rfq.number}</BackLink>
        <PageHeader
          title="Confronto offerte"
          description={`${comparison.rfqNumber} — ${rfq.title}. Offerte ordinate per nome del fornitore: nessuna classifica.`}
        />
      </div>

      {actionError !== null && (
        <ProblemAlert
          error={actionError}
          title="Selezione non riuscita"
          onRetry={() => {
            setActionError(null);
            void rfqQuery.refetch();
            void comparisonQuery.refetch();
          }}
        />
      )}

      {selectedOffer && (
        <Card className="p-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="text-sm font-semibold text-text">
                Richiesta aggiudicata a {selectedOffer.supplierName}
              </p>
              <p className="mt-0.5 text-sm text-text-muted">
                Totale {formatMoney(selectedOffer.total, selectedOffer.currency)}. L&apos;ordine
                nasce dall&apos;offerta selezionata.
              </p>
            </div>
            <OrderFromOffer offerId={selectedOffer.offerId} />
          </div>
        </Card>
      )}

      {comparison.offers.length === 0 ? (
        <EmptyState
          icon={<IconChart className="size-8" />}
          title="Nessuna offerta da confrontare"
          description="Le offerte compaiono qui dopo essere state presentate dai fornitori."
          actionLabel="Torna alla richiesta"
          to={`/rfqs/${rfq.id}`}
        />
      ) : (
        <Card className="overflow-hidden">
          <div className="relative overflow-x-auto">
            <table className="min-w-full text-sm">
              <caption className="sr-only">
                Confronto delle offerte per riga della richiesta
              </caption>
              <thead className="bg-surface-muted text-left text-xs text-text-muted">
                <tr>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Riga della richiesta
                  </th>
                  {comparison.offers.map((offer) => (
                    <th
                      key={offer.offerId}
                      scope="col"
                      className="min-w-[11rem] px-4 py-3 align-top font-medium"
                    >
                      <div className="space-y-1">
                        <p className="text-sm font-semibold text-text">{offer.supplierName}</p>
                        <span className="flex flex-wrap items-center gap-1.5">
                          <OfferStatusBadge status={offer.status} />
                          {offer.expired && <Badge tone="danger">Scaduta</Badge>}
                        </span>
                        <p className="font-normal text-text-muted tabular-nums">
                          Totale {formatMoney(offer.total, offer.currency)}
                        </p>
                        <p className="font-normal text-text-muted">
                          Valida fino al {formatBusinessDate(offer.validUntil)}
                        </p>
                        {isSelectable(offer) && (
                          <Button
                            size="sm"
                            variant="primary"
                            className="mt-1"
                            onClick={() => setOfferToSelect(offer.offerId)}
                          >
                            Seleziona
                          </Button>
                        )}
                      </div>
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {comparison.lines.map((line) => (
                  <tr key={line.rfqLineId} className="border-t border-border">
                    <th
                      scope="row"
                      className="min-w-[12rem] px-4 py-3 text-left align-top font-normal"
                    >
                      <p className="font-mono text-xs text-text-muted">{line.sku}</p>
                      <p className="font-medium text-text">{line.productName}</p>
                      <p className="text-xs text-text-muted">
                        {formatQuantity(line.quantity)} {line.unitOfMeasure}
                      </p>
                    </th>
                    {comparison.offers.map((offer) => {
                      const quote =
                        line.quotes.find((item) => item.offerId === offer.offerId) ?? null;
                      return (
                        <td key={offer.offerId} className="px-4 py-3 align-top">
                          {quote ? (
                            <div className="space-y-0.5">
                              <p className="font-medium text-text tabular-nums">
                                {formatMoney(quote.unitPrice, comparison.currency)}
                              </p>
                              <p className="text-xs text-text-muted">
                                Totale riga {formatMoney(quote.lineTotal, comparison.currency)}
                              </p>
                              <p className="text-xs text-text-muted">
                                {quote.leadTimeDays} gg di consegna
                              </p>
                              {quote.note && (
                                <p className="text-xs text-text-muted">{quote.note}</p>
                              )}
                            </div>
                          ) : (
                            <span className="text-text-muted">{EMPTY_VALUE}</span>
                          )}
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      <ConfirmDialog
        open={candidate !== null}
        title={candidate ? `Selezionare l'offerta di ${candidate.supplierName}?` : ''}
        message="L'offerta diventa la vincitrice della richiesta e le altre offerte presentate vengono rifiutate. L'operazione è definitiva."
        confirmLabel="Seleziona offerta"
        cancelLabel="Non selezionare"
        pending={pending}
        onConfirm={() => void confirmSelection()}
        onClose={() => setOfferToSelect(null)}
      />
    </div>
  );
}
