import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';

import { getSupplier, updateSupplier } from '../../api/endpoints';
import { SupplierForm, type SupplierFormValues } from '../../components/suppliers/SupplierForm';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';

/**
 * Modifica di un fornitore: `PATCH /api/v1/suppliers/{id}` con tutti i campi e lo stato attivo.
 *
 * Lo stato attivo è un campo del modulo come gli altri (lo mostra `showActive`): segue il
 * fornitore caricato e non può restare stantio cambiando indirizzo. Il modulo viene rimontato per
 * ogni fornitore (`key`), così i valori iniziali sono sempre quelli letti dal server. Un campo
 * facoltativo lasciato vuoto viene inviato come stringa vuota, che il server traduce in `null`: è
 * il modo per cancellare un recapito. Disattivare il fornitore non lo nasconde: resta leggibile e
 * modificabile, ma non è più invitabile in nuove richieste né selezionabile in nuove offerte.
 */
export function SupplierEditPage() {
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
  const initialValues: SupplierFormValues = {
    name: supplier.name,
    vatNumber: supplier.vatNumber,
    email: supplier.email ?? '',
    phone: supplier.phone ?? '',
    addressLine: supplier.addressLine ?? '',
    city: supplier.city ?? '',
    postalCode: supplier.postalCode ?? '',
    countryCode: supplier.countryCode ?? '',
    active: supplier.active,
  };

  const onSubmit = async (values: SupplierFormValues) => {
    await updateSupplier(supplier.id, {
      name: values.name.trim(),
      vatNumber: values.vatNumber.trim(),
      email: values.email.trim(),
      phone: values.phone.trim(),
      addressLine: values.addressLine.trim(),
      city: values.city.trim(),
      postalCode: values.postalCode.trim(),
      countryCode: values.countryCode.trim().toUpperCase(),
      active: values.active,
    });
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['supplier', supplier.id] }),
      queryClient.invalidateQueries({ queryKey: ['suppliers'] }),
      queryClient.invalidateQueries({ queryKey: ['suppliers', 'options'] }),
    ]);
    navigate(`/suppliers/${supplier.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/suppliers/${supplier.id}`}>{supplier.name}</BackLink>
        <PageHeader title="Modifica fornitore" description={supplier.vatNumber} />
      </div>
      <SupplierForm
        key={supplier.id}
        initialValues={initialValues}
        submitLabel="Salva modifiche"
        onSubmit={onSubmit}
        onCancelTo={`/suppliers/${supplier.id}`}
        showActive
      />
      <p className="text-xs text-text-muted">
        Un fornitore disattivato resta leggibile e modificabile, ma non si invita più nelle nuove
        richieste di offerta né si seleziona in nuove offerte.
      </p>
    </div>
  );
}
