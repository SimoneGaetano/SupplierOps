import { useQuery } from '@tanstack/react-query';
import { useParams } from 'react-router-dom';

import { getDelivery } from '../../api/endpoints';
import { Card } from '../../components/ui/Card';
import { DetailItem } from '../../components/ui/DetailItem';
import { BackLink } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { formatInstant, formatQuantity, formatText } from '../../lib/format';

/**
 * Dettaglio di una consegna registrata: data, chi l'ha ricevuta, nota e righe con le quantità di
 * questa consegna (non le cumulative, che stanno sulle righe dell'ordine).
 */
export function DeliveryDetailPage() {
  const { deliveryId = '' } = useParams();
  const query = useQuery({
    queryKey: ['delivery', deliveryId],
    queryFn: () => getDelivery(deliveryId),
    enabled: deliveryId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/orders">Ordini</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare la consegna"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const delivery = query.data;

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/orders/${delivery.orderId}`}>Ordine {delivery.orderNumber}</BackLink>
        <h1 className="text-2xl font-bold tracking-tight text-text">Consegna</h1>
        <p className="text-sm text-text-muted">
          Registrata il {formatInstant(delivery.deliveredAt)} sull&apos;ordine{' '}
          {delivery.orderNumber}
        </p>
      </div>

      <section aria-label="Dati della consegna" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Dati della consegna</h2>
        <Card className="p-4 sm:p-5">
          <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Registrata il" value={formatInstant(delivery.deliveredAt)} />
            <DetailItem label="Ricevuta da" value={formatText(delivery.receivedBy)} />
            <DetailItem label="Righe" value={String(delivery.lines.length)} />
            <DetailItem
              label="Nota"
              value={formatText(delivery.note)}
              className="md:col-span-2 lg:col-span-3"
            />
          </dl>
        </Card>
      </section>

      <section aria-label="Righe della consegna" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Righe della consegna</h2>
        <Card className="overflow-hidden">
          <div className="relative overflow-x-auto">
            <table className="min-w-full text-sm">
              <caption className="sr-only">Righe della consegna</caption>
              <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                <tr>
                  <th scope="col" className="px-4 py-3 font-medium">
                    SKU
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Descrizione
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Quantità consegnata
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Nota
                  </th>
                </tr>
              </thead>
              <tbody>
                {delivery.lines.map((line) => (
                  <tr key={line.id} className="border-t border-border">
                    <td className="px-4 py-3 font-mono text-text-muted">{line.sku}</td>
                    <td className="px-4 py-3 font-medium text-text">
                      {line.description}
                      <span className="block text-xs font-normal text-text-muted">
                        {line.unitOfMeasure}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-text tabular-nums">
                      {formatQuantity(line.quantityDelivered)}
                    </td>
                    <td className="px-4 py-3 text-text-muted">{formatText(line.note)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      </section>
    </div>
  );
}
