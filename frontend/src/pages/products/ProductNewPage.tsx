import { useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';

import { createProduct } from '../../api/endpoints';
import { ProductForm, type ProductFormValues } from '../../components/products/ProductForm';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { nullIfBlank } from '../../lib/text';

const EMPTY_VALUES: ProductFormValues = {
  sku: '',
  name: '',
  description: '',
  unitOfMeasure: 'PIECE',
  active: true,
};

/** Creazione di un articolo di catalogo: `POST /api/v1/products` e poi il dettaglio. */
export function ProductNewPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const onSubmit = async (values: ProductFormValues) => {
    const created = await createProduct({
      sku: values.sku.trim(),
      name: values.name.trim(),
      description: nullIfBlank(values.description),
      unitOfMeasure: values.unitOfMeasure,
    });
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['products'] }),
      queryClient.invalidateQueries({ queryKey: ['products', 'options'] }),
    ]);
    navigate(`/products/${created.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/products">Prodotti</BackLink>
        <PageHeader
          title="Nuovo prodotto"
          description="Lo SKU è unico e viene salvato in maiuscolo; a catalogo non esiste un prezzo (vive nelle offerte)."
        />
      </div>
      <ProductForm
        initialValues={EMPTY_VALUES}
        submitLabel="Crea prodotto"
        onSubmit={onSubmit}
        onCancelTo="/products"
      />
    </div>
  );
}
