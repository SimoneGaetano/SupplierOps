import { useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';

import { createSupplier } from '../../api/endpoints';
import { SupplierForm, type SupplierFormValues } from '../../components/suppliers/SupplierForm';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { nullIfBlank } from '../../lib/text';

const EMPTY_VALUES: SupplierFormValues = {
  name: '',
  vatNumber: '',
  email: '',
  phone: '',
  addressLine: '',
  city: '',
  postalCode: '',
  countryCode: 'IT',
  active: true,
};

/**
 * Creazione di un fornitore: `POST /api/v1/suppliers` e poi il dettaglio del fornitore appena
 * creato. La partita IVA viaggia come digitata e la normalizza il server (spazi rimossi, maiuscolo).
 */
export function SupplierNewPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const onSubmit = async (values: SupplierFormValues) => {
    const created = await createSupplier({
      name: values.name.trim(),
      vatNumber: values.vatNumber.trim(),
      email: nullIfBlank(values.email),
      phone: nullIfBlank(values.phone),
      addressLine: nullIfBlank(values.addressLine),
      city: nullIfBlank(values.city),
      postalCode: nullIfBlank(values.postalCode),
      countryCode: values.countryCode.trim().toUpperCase(),
    });
    await queryClient.invalidateQueries({ queryKey: ['suppliers'] });
    navigate(`/suppliers/${created.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/suppliers">Fornitori</BackLink>
        <PageHeader
          title="Nuovo fornitore"
          description="Ragione sociale e partita IVA sono obbligatorie; gli altri dati si possono aggiungere anche dopo."
        />
      </div>
      <SupplierForm
        initialValues={EMPTY_VALUES}
        submitLabel="Crea fornitore"
        onSubmit={onSubmit}
        onCancelTo="/suppliers"
      />
    </div>
  );
}
