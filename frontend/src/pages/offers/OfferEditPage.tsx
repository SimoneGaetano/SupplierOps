import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';

import { getOffer, getRfq, replaceOfferLines, updateOffer } from '../../api/endpoints';
import type { OfferDetailResponse, RfqDetailResponse } from '../../api/types';
import {
  OfferForm,
  type OfferFormSubmission,
  type OfferFormValues,
} from '../../components/offers/OfferForm';
import { Alert } from '../../components/ui/Alert';
import { LinkButton } from '../../components/ui/Button';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';

function initialValuesOf(offer: OfferDetailResponse, rfq: RfqDetailResponse): OfferFormValues {
  return {
    supplierId: offer.supplierId,
    validUntil: offer.validUntil ?? '',
    note: offer.note ?? '',
    lines: rfq.lines.map((line) => {
      const existing = offer.lines.find((item) => item.rfqLineId === line.id);
      return {
        rfqLineId: line.id,
        unitPrice: existing ? String(existing.unitPrice) : '',
        leadTimeDays: existing ? String(existing.leadTimeDays) : '',
        note: existing?.note ?? '',
      };
    }),
  };
}

/**
 * Modifica di una bozza d'offerta: validità, nota e righe (prezzo, giorni, nota per ogni riga
 * della richiesta). Le due chiamate (`PUT /offers/{id}` e `PUT /offers/{id}/lines`) sono in
 * sequenza, perché l'API le tiene separate. Fuori dalla bozza l'offerta è una dichiarazione del
 * fornitore e non si modifica più: la pagina lo dice e il server risponderebbe `409`.
 */
export function OfferEditPage() {
  const { offerId = '' } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const offerQuery = useQuery({
    queryKey: ['offer', offerId],
    queryFn: () => getOffer(offerId),
    enabled: offerId !== '',
  });
  const rfqId = offerQuery.data?.rfqId ?? '';
  const rfqQuery = useQuery({
    queryKey: ['rfq', rfqId],
    queryFn: () => getRfq(rfqId),
    enabled: rfqId !== '',
  });

  const loadError = offerQuery.error ?? rfqQuery.error;
  if (loadError) {
    return (
      <div className="space-y-4">
        <BackLink to={`/offers/${offerId}`}>Offerta</BackLink>
        <ProblemAlert
          error={loadError}
          title="Impossibile caricare l'offerta"
          onRetry={() => {
            void offerQuery.refetch();
            void rfqQuery.refetch();
          }}
        />
      </div>
    );
  }
  if (
    offerQuery.isLoading ||
    !offerQuery.data ||
    (rfqId !== '' && (rfqQuery.isLoading || !rfqQuery.data))
  ) {
    return <DetailSkeleton />;
  }

  const offer = offerQuery.data;
  const rfq = rfqQuery.data;
  if (!rfq) {
    return <DetailSkeleton />;
  }

  if (offer.status !== 'DRAFT') {
    return (
      <div className="space-y-4">
        <BackLink to={`/offers/${offer.id}`}>{offer.supplierName}</BackLink>
        <Alert tone="info" title="L'offerta non è più in bozza">
          Righe, nota e validità si modificano solo in bozza: dopo la presentazione l&apos;offerta è
          una dichiarazione del fornitore.
        </Alert>
        <LinkButton to={`/offers/${offer.id}`} variant="secondary">
          Apri l&apos;offerta
        </LinkButton>
      </div>
    );
  }

  const onSubmit = async (submission: OfferFormSubmission) => {
    await updateOffer(offer.id, {
      validUntil: submission.validUntil,
      note: submission.note,
    });
    await replaceOfferLines(offer.id, submission.lines);
    void queryClient.invalidateQueries({ queryKey: ['offer', offer.id] });
    void queryClient.invalidateQueries({ queryKey: ['rfq-offers', offer.rfqId] });
    void queryClient.invalidateQueries({ queryKey: ['offer-comparison', offer.rfqId] });
    navigate(`/offers/${offer.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/offers/${offer.id}`}>{offer.rfqNumber}</BackLink>
        <PageHeader
          title="Modifica righe dell'offerta"
          description={`${offer.supplierName} — ${offer.rfqNumber}`}
        />
      </div>
      <OfferForm
        rfqLines={rfq.lines}
        initialValues={initialValuesOf(offer, rfq)}
        submitLabel="Salva modifiche"
        cancelTo={`/offers/${offer.id}`}
        onSubmit={onSubmit}
      />
    </div>
  );
}
