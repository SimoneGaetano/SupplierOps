import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useParams } from 'react-router-dom';

import { getProduct, updateProduct } from '../api/endpoints';
import { usePermissions } from '../auth/usePermissions';
import { Button, LinkButton } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { DetailItem } from '../components/ui/DetailItem';
import { BackLink } from '../components/ui/PageHeader';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { DetailSkeleton } from '../components/ui/Skeleton';
import { StatusBadge } from '../components/ui/StatusBadge';
import { formatInstant, formatText } from '../lib/format';

/**
 * Dettaglio di un articolo di catalogo; con PM o BUYER si apre anche la modifica e c'è l'azione
 * rapida «Disattiva»/«Riattiva» (con conferma): un prodotto disattivato resta leggibile e nello
 * storico degli ordini, ma non si seleziona più nelle nuove richieste di offerta.
 */
export function ProductDetailPage() {
  const { productId = '' } = useParams();
  const { canWrite } = usePermissions();
  const queryClient = useQueryClient();
  const [toggleOpen, setToggleOpen] = useState(false);
  const [pending, setPending] = useState(false);
  const [actionError, setActionError] = useState<unknown>(null);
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

  const toggleActive = async () => {
    setPending(true);
    setActionError(null);
    try {
      await updateProduct(product.id, { active: !product.active });
      setToggleOpen(false);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['product', product.id] }),
        queryClient.invalidateQueries({ queryKey: ['products'] }),
        queryClient.invalidateQueries({ queryKey: ['products', 'options'] }),
      ]);
    } catch (error) {
      setToggleOpen(false);
      setActionError(error);
    } finally {
      setPending(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/products">Prodotti</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-text">{product.name}</h1>
          <StatusBadge active={product.active} />
        </div>
        <p className="font-mono text-sm text-text-muted">{product.sku}</p>
        {canWrite && (
          <div className="flex flex-wrap items-center gap-2">
            <LinkButton to={`/products/${product.id}/edit`} variant="primary" size="sm">
              Modifica prodotto
            </LinkButton>
            <Button variant="secondary" size="sm" onClick={() => setToggleOpen(true)}>
              {product.active ? 'Disattiva prodotto' : 'Riattiva prodotto'}
            </Button>
          </div>
        )}
      </div>

      {actionError !== null && <ProblemAlert error={actionError} title="Operazione non riuscita" />}

      <section aria-label="Dati del prodotto" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Dati del prodotto</h2>
        <Card className="p-4 sm:p-5">
          <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Unità di misura" value={product.unitOfMeasure} />
            <DetailItem label="Creato il" value={formatInstant(product.createdAt)} />
            <DetailItem label="Aggiornato il" value={formatInstant(product.updatedAt)} />
            <DetailItem
              label="Descrizione"
              value={formatText(product.description)}
              className="md:col-span-2 lg:col-span-3"
            />
          </dl>
        </Card>
      </section>

      <ConfirmDialog
        open={toggleOpen}
        title={product.active ? 'Disattivare il prodotto?' : 'Riattivare il prodotto?'}
        message={
          product.active
            ? `${product.name} resterà leggibile e nello storico, ma non si potrà più selezionare nelle nuove richieste di offerta.`
            : `${product.name} tornerà selezionabile nelle nuove richieste di offerta.`
        }
        confirmLabel={product.active ? 'Disattiva prodotto' : 'Riattiva prodotto'}
        cancelLabel="Annulla"
        pending={pending}
        onConfirm={() => void toggleActive()}
        onClose={() => setToggleOpen(false)}
      />
    </div>
  );
}
