import { useQuery } from '@tanstack/react-query';
import { useParams } from 'react-router-dom';

import { getProduct } from '../api/endpoints';
import { Card } from '../components/ui/Card';
import { DetailItem } from '../components/ui/DetailItem';
import { BackLink } from '../components/ui/PageHeader';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { DetailSkeleton } from '../components/ui/Skeleton';
import { StatusBadge } from '../components/ui/StatusBadge';
import { formatInstant, formatText } from '../lib/format';

/** Dettaglio di un articolo di catalogo. */
export function ProductDetailPage() {
  const { productId = '' } = useParams();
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

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/products">Prodotti</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-text">{product.name}</h1>
          <StatusBadge active={product.active} />
        </div>
        <p className="font-mono text-sm text-text-muted">{product.sku}</p>
      </div>

      <section aria-label="Dati del prodotto" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Dati del prodotto</h2>
        <Card className="p-5">
          <dl className="grid gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Unità di misura" value={product.unitOfMeasure} />
            <DetailItem label="Creato il" value={formatInstant(product.createdAt)} />
            <DetailItem label="Aggiornato il" value={formatInstant(product.updatedAt)} />
            <DetailItem
              label="Descrizione"
              value={formatText(product.description)}
              className="sm:col-span-2 lg:col-span-3"
            />
          </dl>
        </Card>
      </section>
    </div>
  );
}
