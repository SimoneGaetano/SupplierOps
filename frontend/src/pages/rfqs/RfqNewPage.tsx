import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';

import { createRfq, listProducts, listSuppliers } from '../../api/endpoints';
import type { CreateRfqRequest } from '../../api/types';
import {
  RfqForm,
  type RfqFormValues,
  type RfqProductOption,
  type RfqSupplierOption,
} from '../../components/rfqs/RfqForm';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';

const EMPTY_VALUES: RfqFormValues = {
  title: '',
  description: '',
  dueDate: '',
  lines: [{ productId: '', quantity: '', note: '' }],
  suppliers: [],
};

/**
 * Creazione di una richiesta di offerta in bozza.
 *
 * I prodotti e i fornitori selezionabili vengono dagli elenchi esistenti (solo attivi): una volta
 * scelti, il modulo invia `POST /api/v1/rfqs` con righe e invitati insieme e apre il dettaglio
 * della bozza appena creata. Gli errori del server tornano sotto i campi del modulo.
 */
export function RfqNewPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const productsQuery = useQuery({
    queryKey: ['products', 'options'],
    queryFn: () => listProducts({ page: 0, size: 100, active: true, sort: 'name,asc' }),
  });
  const suppliersQuery = useQuery({
    queryKey: ['suppliers', 'options'],
    queryFn: () => listSuppliers({ page: 0, size: 100, active: true, sort: 'name,asc' }),
  });

  const loadError = productsQuery.error ?? suppliersQuery.error;
  if (loadError) {
    return (
      <div className="space-y-4">
        <BackLink to="/rfqs">Richieste di offerta</BackLink>
        <ProblemAlert
          error={loadError}
          title="Impossibile caricare prodotti e fornitori"
          onRetry={() => {
            void productsQuery.refetch();
            void suppliersQuery.refetch();
          }}
        />
      </div>
    );
  }
  if (
    productsQuery.isLoading ||
    suppliersQuery.isLoading ||
    !productsQuery.data ||
    !suppliersQuery.data
  ) {
    return <DetailSkeleton />;
  }

  const productOptions: RfqProductOption[] = productsQuery.data.content.map((product) => ({
    id: product.id,
    label: `${product.sku} — ${product.name}`,
  }));
  const supplierOptions: RfqSupplierOption[] = suppliersQuery.data.content.map((supplier) => ({
    id: supplier.id,
    name: supplier.name,
    active: supplier.active,
  }));

  const onSubmit = async (request: CreateRfqRequest) => {
    const created = await createRfq(request);
    void queryClient.invalidateQueries({ queryKey: ['rfqs'] });
    navigate(`/rfqs/${created.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/rfqs">Richieste di offerta</BackLink>
        <PageHeader
          title="Nuova richiesta di offerta"
          description="Nasce in bozza: righe, fornitori e scadenza si possono ancora cambiare prima dell'invio."
        />
      </div>
      <RfqForm
        initialValues={EMPTY_VALUES}
        productOptions={productOptions}
        supplierOptions={supplierOptions}
        submitLabel="Crea richiesta di offerta"
        onSubmit={onSubmit}
        onCancelTo="/rfqs"
      />
    </div>
  );
}
