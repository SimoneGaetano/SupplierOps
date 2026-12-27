import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';

import { getSupplier, updateSupplierContact } from '../../api/endpoints';
import {
  SupplierContactForm,
  type SupplierContactFormValues,
} from '../../components/suppliers/SupplierContactForm';
import { Alert } from '../../components/ui/Alert';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';

/**
 * Modifica di un contatto del fornitore: `PATCH /api/v1/suppliers/{id}/contacts/{contactId}`.
 *
 * Il contatto si cerca nei contatti del fornitore restituiti dal dettaglio (l'API non ha una
 * lettura per singolo contatto): un identificativo di un altro fornitore è indistinguibile da uno
 * inesistente e il server risponde comunque `404 not_found`.
 */
export function SupplierContactEditPage() {
  const { supplierId = '', contactId = '' } = useParams();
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
  const contact = supplier.contacts.find((candidate) => candidate.id === contactId);
  if (!contact) {
    return (
      <div className="space-y-4">
        <BackLink to={`/suppliers/${supplier.id}`}>{supplier.name}</BackLink>
        <Alert tone="warning" title="Contatto non trovato">
          <p>Il contatto non appartiene a questo fornitore o non esiste più.</p>
        </Alert>
      </div>
    );
  }

  const initialValues: SupplierContactFormValues = {
    fullName: contact.fullName,
    email: contact.email,
    phone: contact.phone ?? '',
    jobTitle: contact.jobTitle ?? '',
    primaryContact: contact.primaryContact,
  };

  const onSubmit = async (values: SupplierContactFormValues) => {
    await updateSupplierContact(supplier.id, contact.id, {
      fullName: values.fullName.trim(),
      email: values.email.trim(),
      phone: values.phone.trim(),
      jobTitle: values.jobTitle.trim(),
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
          title="Modifica contatto"
          description={`Referente di ${supplier.name}: ${contact.email}`}
        />
      </div>
      <SupplierContactForm
        initialValues={initialValues}
        submitLabel="Salva modifiche"
        onSubmit={onSubmit}
        onCancelTo={`/suppliers/${supplier.id}`}
      />
    </div>
  );
}
