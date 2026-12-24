import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';

import { createOffer, getRfq, listRfqOffers, replaceOfferLines } from '../../api/endpoints';
import type { RfqDetailResponse } from '../../api/types';
import {
  OfferForm,
  type OfferFormSubmission,
  type OfferFormValues,
  type OfferSupplierOption,
} from '../../components/offers/OfferForm';
import { Alert } from '../../components/ui/Alert';
import { LinkButton } from '../../components/ui/Button';
import { EmptyState } from '../../components/ui/EmptyState';
import { IconSearchEmpty } from '../../components/ui/icons';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';

interface OfferFormForRfqProps {
  rfq: RfqDetailResponse;
  supplierOptions: OfferSupplierOption[];
}

function OfferFormForRfq({ rfq, supplierOptions }: OfferFormForRfqProps) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [partialOfferId, setPartialOfferId] = useState<string | null>(null);
  const initialValues: OfferFormValues = {
    supplierId: '',
    validUntil: '',
    note: '',
    lines: rfq.lines.map((line) => ({
      rfqLineId: line.id,
      unitPrice: '',
      leadTimeDays: '',
      note: '',
    })),
  };

  const onSubmit = async (submission: OfferFormSubmission) => {
    setPartialOfferId(null);
    const created = await createOffer(rfq.id, {
      supplierId: submission.supplierId,
      currency: 'EUR',
      validUntil: submission.validUntil,
      note: submission.note,
    });
    try {
      await replaceOfferLines(created.id, submission.lines);
    } catch (error) {
      // La bozza esiste già: senza righe resta modificabile dal dettaglio. Si mostra l'errore e
      // il collegamento alla bozza creata, invece di lasciare l'utente davanti a un errore muto.
      setPartialOfferId(created.id);
      void queryClient.invalidateQueries({ queryKey: ['rfq-offers', rfq.id] });
      throw error;
    }
    void queryClient.invalidateQueries({ queryKey: ['rfq-offers', rfq.id] });
    void queryClient.invalidateQueries({ queryKey: ['offer-comparison', rfq.id] });
    navigate(`/offers/${created.id}`);
  };

  return (
    <>
      {partialOfferId && (
        <Alert tone="warning" title="Bozza creata, righe non salvate">
          <p>
            L&apos;offerta è stata registrata come bozza ma le righe non sono state salvate: puoi
            completarle dal dettaglio.
          </p>
          <LinkButton
            to={`/offers/${partialOfferId}`}
            variant="secondary"
            size="sm"
            className="mt-2"
          >
            Apri la bozza creata
          </LinkButton>
        </Alert>
      )}
      <OfferForm
        rfqLines={rfq.lines}
        initialValues={initialValues}
        supplierOptions={supplierOptions}
        submitLabel="Registra offerta"
        cancelTo={`/rfqs/${rfq.id}`}
        onSubmit={onSubmit}
      />
    </>
  );
}

const RFQ_STATUS_LABEL: Record<string, string> = {
  DRAFT: 'Bozza',
  SENT: 'Inviata',
  CLOSED: 'Chiusa',
  CANCELLED: 'Annullata',
  AWARDED: 'Aggiudicata',
};

/**
 * Registrazione manuale di un'offerta per conto di un fornitore invitato.
 *
 * Si parte dalla richiesta di offerta: i fornitori selezionabili sono gli invitati attivi che non
 * hanno già un'offerta (una per coppia richiesta/fornitore), e per ogni riga della richiesta si
 * indicano prezzo unitario, giorni di consegna e nota. L'offerta nasce in bozza; presentarla resta
 * un atto separato sul dettaglio.
 */
export function OfferNewPage() {
  const { rfqId = '' } = useParams();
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

  const loadError = rfqQuery.error ?? offersQuery.error;
  if (loadError) {
    return (
      <div className="space-y-4">
        <BackLink to={`/rfqs/${rfqId}`}>Richiesta di offerta</BackLink>
        <ProblemAlert
          error={loadError}
          title="Impossibile caricare la richiesta di offerta"
          onRetry={() => {
            void rfqQuery.refetch();
            void offersQuery.refetch();
          }}
        />
      </div>
    );
  }
  if (rfqQuery.isLoading || offersQuery.isLoading || !rfqQuery.data || !offersQuery.data) {
    return <DetailSkeleton />;
  }

  const rfq = rfqQuery.data;
  const supplied = new Set(offersQuery.data.map((offer) => offer.supplierId));
  const supplierOptions: OfferSupplierOption[] = rfq.suppliers.map((supplier) => {
    const already = supplied.has(supplier.supplierId);
    const suffix = already ? ' (offerta già registrata)' : !supplier.active ? ' (non attivo)' : '';
    return {
      id: supplier.supplierId,
      label: `${supplier.supplierName}${suffix}`,
      disabled: already || !supplier.active,
    };
  });
  const hasAvailableSupplier = supplierOptions.some((option) => !option.disabled);

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/rfqs/${rfq.id}`}>{rfq.number}</BackLink>
        <PageHeader
          title="Registra offerta"
          description={`${rfq.number} — ${rfq.title}. L'offerta nasce in bozza: si presenta dal suo dettaglio.`}
        />
      </div>

      {rfq.status !== 'SENT' ? (
        <>
          <Alert tone="info" title="La richiesta non accetta nuove offerte">
            Si registra un&apos;offerta solo su una richiesta inviata e non ancora scaduta. Lo stato
            attuale è «{RFQ_STATUS_LABEL[rfq.status] ?? rfq.status}».
          </Alert>
          <LinkButton to={`/rfqs/${rfq.id}`} variant="secondary">
            Torna alla richiesta
          </LinkButton>
        </>
      ) : !hasAvailableSupplier ? (
        <EmptyState
          icon={<IconSearchEmpty className="size-8" />}
          title="Nessun fornitore disponibile"
          description="Tutti i fornitori invitati hanno già un'offerta oppure non sono attivi."
          actionLabel="Torna alla richiesta"
          to={`/rfqs/${rfq.id}`}
        />
      ) : (
        <OfferFormForRfq rfq={rfq} supplierOptions={supplierOptions} />
      )}
    </div>
  );
}
