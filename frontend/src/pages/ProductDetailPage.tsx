import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router-dom';

import { getProduct } from '../api/endpoints';
import { ProblemAlert } from '../components/ProblemAlert';
import { StatusBadge } from '../components/StatusBadge';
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
      <div className="space-y-3">
        <Link to="/products" className="text-sm font-medium text-sky-700 hover:underline">
          ← Prodotti
        </Link>
        <ProblemAlert error={query.error} />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <p role="status">Caricamento prodotto…</p>;
  }

  const product = query.data;

  return (
    <div className="space-y-6">
      <div>
        <Link to="/products" className="text-sm font-medium text-sky-700 hover:underline">
          ← Prodotti
        </Link>
        <div className="mt-2 flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">{product.name}</h1>
          <StatusBadge active={product.active} />
        </div>
        <p className="mt-1 font-mono text-sm text-slate-600">{product.sku}</p>
      </div>

      <dl className="grid gap-3 rounded-xl border border-slate-200 bg-white p-5 text-sm sm:grid-cols-2">
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Unità di misura</dt>
          <dd className="mt-0.5 text-slate-800">{product.unitOfMeasure}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Creato il</dt>
          <dd className="mt-0.5 text-slate-800">{formatInstant(product.createdAt)}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Aggiornato il</dt>
          <dd className="mt-0.5 text-slate-800">{formatInstant(product.updatedAt)}</dd>
        </div>
        <div className="sm:col-span-2">
          <dt className="text-xs uppercase tracking-wide text-slate-500">Descrizione</dt>
          <dd className="mt-0.5 whitespace-pre-line text-slate-800">
            {formatText(product.description)}
          </dd>
        </div>
      </dl>
    </div>
  );
}
