import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';

import {
  getRfq,
  listProducts,
  listSuppliers,
  replaceRfqLines,
  replaceRfqSuppliers,
  updateRfq,
} from '../../api/endpoints';
import type { CreateRfqRequest, RfqDetailResponse } from '../../api/types';
import {
  RfqForm,
  type RfqFormValues,
  type RfqProductOption,
  type RfqSupplierOption,
} from '../../components/rfqs/RfqForm';
import { Alert } from '../../components/ui/Alert';
import { LinkButton } from '../../components/ui/Button';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';

function initialValuesOf(rfq: RfqDetailResponse): RfqFormValues {
  return {
    title: rfq.title,
    description: rfq.description ?? '',
    dueDate: rfq.dueDate ?? '',
    lines: rfq.lines.map((line) => ({
      productId: line.productId,
      quantity: String(line.quantity),
      note: line.note ?? '',
    })),
    suppliers: rfq.suppliers.map((supplier) => supplier.supplierId),
  };
}

/**
 * Modifica della bozza: intestazione, righe e fornitori invitati si sostituiscono per intero.
 *
 * L'API ha tre `PUT` separati (intestazione, righe, invitati) e il modulo li chiama in sequenza;
 * se uno fallisce gli altri già riusciti restano scritti e l'errore si mostra col codice vero.
 * Fuori dalla bozza i pulsanti di modifica non esistono: se qualcun altro ha inviato la richiesta
 * nel frattempo, il server risponde `409 rfq_not_editable` e la pagina lo dice.
 */
export function RfqEditPage() {
  const { rfqId = '' } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const rfqQuery = useQuery({
    queryKey: ['rfq', rfqId],
    queryFn: () => getRfq(rfqId),
    enabled: rfqId !== '',
  });
  const productsQuery = useQuery({
    queryKey: ['products', 'options'],
    queryFn: () => listProducts({ page: 0, size: 100, active: true, sort: 'name,asc' }),
  });
  const suppliersQuery = useQuery({
    queryKey: ['suppliers', 'options'],
    queryFn: () => listSuppliers({ page: 0, size: 100, active: true, sort: 'name,asc' }),
  });

  const loadError = rfqQuery.error ?? productsQuery.error ?? suppliersQuery.error;
  if (loadError) {
    return (
      <div className="space-y-4">
        <BackLink to={`/rfqs/${rfqId}`}>Richiesta di offerta</BackLink>
        <ProblemAlert
          error={loadError}
          title="Impossibile caricare la richiesta di offerta"
          onRetry={() => {
            void rfqQuery.refetch();
            void productsQuery.refetch();
            void suppliersQuery.refetch();
          }}
        />
      </div>
    );
  }
  if (
    rfqQuery.isLoading ||
    productsQuery.isLoading ||
    suppliersQuery.isLoading ||
    !rfqQuery.data ||
    !productsQuery.data ||
    !suppliersQuery.data
  ) {
    return <DetailSkeleton />;
  }

  const rfq = rfqQuery.data;
  if (rfq.status !== 'DRAFT') {
    return (
      <div className="space-y-4">
        <BackLink to={`/rfqs/${rfq.id}`}>{rfq.number}</BackLink>
        <Alert tone="info" title="La richiesta non è più in bozza">
          Righe, fornitori invitati e scadenza si modificano solo in bozza. Dopo l&apos;invio il
          documento è congelato.
        </Alert>
        <LinkButton to={`/rfqs/${rfq.id}`} variant="secondary">
          Apri la richiesta
        </LinkButton>
      </div>
    );
  }

  const productOptions: RfqProductOption[] = productsQuery.data.content.map((product) => ({
    id: product.id,
    label: `${product.sku} — ${product.name}`,
  }));
  for (const line of rfq.lines) {
    if (!productOptions.some((option) => option.id === line.productId)) {
      productOptions.push({
        id: line.productId,
        label: `${line.sku} — ${line.productName} (non attivo)`,
      });
    }
  }
  const supplierOptions: RfqSupplierOption[] = suppliersQuery.data.content.map((supplier) => ({
    id: supplier.id,
    name: supplier.name,
    active: supplier.active,
  }));
  for (const invited of rfq.suppliers) {
    if (!supplierOptions.some((option) => option.id === invited.supplierId)) {
      supplierOptions.push({
        id: invited.supplierId,
        name: invited.supplierName,
        active: invited.active,
      });
    }
  }

  const onSubmit = async (request: CreateRfqRequest) => {
    await updateRfq(rfq.id, {
      title: request.title,
      description: request.description,
      dueDate: request.dueDate,
    });
    await replaceRfqLines(rfq.id, request.lines);
    await replaceRfqSuppliers(rfq.id, request.suppliers);
    void queryClient.invalidateQueries({ queryKey: ['rfq', rfq.id] });
    void queryClient.invalidateQueries({ queryKey: ['rfqs'] });
    navigate(`/rfqs/${rfq.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/rfqs/${rfq.id}`}>{rfq.number}</BackLink>
        <PageHeader
          title="Modifica richiesta di offerta"
          description={`${rfq.number} — ${rfq.title}`}
        />
      </div>
      <RfqForm
        initialValues={initialValuesOf(rfq)}
        productOptions={productOptions}
        supplierOptions={supplierOptions}
        submitLabel="Salva modifiche"
        onSubmit={onSubmit}
        onCancelTo={`/rfqs/${rfq.id}`}
      />
    </div>
  );
}
