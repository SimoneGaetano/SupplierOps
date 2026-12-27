import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';

import { getProduct, updateProduct } from '../../api/endpoints';
import { ProductForm, type ProductFormValues } from '../../components/products/ProductForm';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';

/**
 * Modifica di un articolo di catalogo: `PATCH /api/v1/products/{id}` con tutti i campi e lo stato
 * attivo. Lo stato attivo vive nel modulo (`showActive`) e il modulo si rimonta per ogni articolo
 * (`key`): cambiando indirizzo i valori vengono sempre dal prodotto caricato, mai da uno stato
 * stantio. Un prodotto disattivato resta leggibile e referenziabile dallo storico, ma non si
 * seleziona più nelle nuove richieste di offerta.
 */
export function ProductEditPage() {
  const { productId = '' } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['product', productId],
    queryFn: () => getProduct(productId),
    enabled: productId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/products">Prodotti</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare il prodotto"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const product = query.data;
  const initialValues: ProductFormValues = {
    sku: product.sku,
    name: product.name,
    description: product.description ?? '',
    unitOfMeasure: product.unitOfMeasure,
    active: product.active,
  };

  const onSubmit = async (values: ProductFormValues) => {
    await updateProduct(product.id, {
      sku: values.sku.trim(),
      name: values.name.trim(),
      description: values.description.trim(),
      unitOfMeasure: values.unitOfMeasure,
      active: values.active,
    });
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['product', product.id] }),
      queryClient.invalidateQueries({ queryKey: ['products'] }),
      queryClient.invalidateQueries({ queryKey: ['products', 'options'] }),
    ]);
    navigate(`/products/${product.id}`);
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/products/${product.id}`}>{product.name}</BackLink>
        <PageHeader title="Modifica prodotto" description={product.sku} />
      </div>
      <ProductForm
        key={product.id}
        initialValues={initialValues}
        submitLabel="Salva modifiche"
        onSubmit={onSubmit}
        onCancelTo={`/products/${product.id}`}
        showActive
      />
    </div>
  );
}
