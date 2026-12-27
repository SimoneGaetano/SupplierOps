import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';

import { createSupplierContact, getSupplier } from '../../api/endpoints';
import {
  SupplierContactForm,
  type SupplierContactFormValues,
} from '../../components/suppliers/SupplierContactForm';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { nullIfBlank } from '../../lib/text';

const EMPTY_VALUES: SupplierContactFormValues = {
  fullName: '',
  email: '',
  phone: '',
  jobTitle: '',
  primaryContact: false,
};

/** Aggiunta di un contatto a un fornitore: `POST /api/v1/suppliers/{id}/contacts`. */
export function SupplierContactNewPage() {
  const { supplierId = '' } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['supplier', supplierId],
    queryFn: () => getSupplier(supplierId),
    enabled: supplierId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/suppliers">Fornitori</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare il fornitore"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const supplier = query.data;

  const onSubmit = async (values: SupplierContactFormValues) => {
    await createSupplierContact(supplier.id, {
      fullName: values.fullName.trim(),
      email: values.email.trim(),
      phone: nullIfBlank(values.phone),
      jobTitle: nullIfBlank(values.jobTitle),
      primaryContact: values.primaryContact,
    });
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['supplier', supplier.id] }),
      queryClient.invalidateQueries({ queryKey: ['suppliers'] }),
    ]);
    navigate(`/suppliers/${supplier.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/suppliers/${supplier.id}`}>{supplier.name}</BackLink>
        <PageHeader
          title="Nuovo contatto"
          description={`Referente di ${supplier.name}: nome ed email sono obbligatori.`}
        />
      </div>
      <SupplierContactForm
        initialValues={EMPTY_VALUES}
        submitLabel="Aggiungi contatto"
        onSubmit={onSubmit}
        onCancelTo={`/suppliers/${supplier.id}`}
      />
    </div>
  );
}
