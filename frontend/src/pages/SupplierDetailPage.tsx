import { useQuery } from '@tanstack/react-query';
import { useParams } from 'react-router-dom';

import { getSupplier } from '../api/endpoints';
import { Card } from '../components/ui/Card';
import { DetailItem } from '../components/ui/DetailItem';
import { EmptyState } from '../components/ui/EmptyState';
import { IconSearchEmpty } from '../components/ui/icons';
import { BackLink } from '../components/ui/PageHeader';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { DetailSkeleton } from '../components/ui/Skeleton';
import { StatusBadge } from '../components/ui/StatusBadge';
import { formatInstant, formatText } from '../lib/format';

/** Dettaglio del fornitore con i contatti (ordinati per nome dall'API). */
export function SupplierDetailPage() {
  const { supplierId = '' } = useParams();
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
  const address = [supplier.addressLine, supplier.postalCode, supplier.city, supplier.countryCode]
    .filter((part) => part !== null && part.trim() !== '')
    .join(', ');

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/suppliers">Fornitori</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-text">{supplier.name}</h1>
          <StatusBadge active={supplier.active} />
        </div>
      </div>

      <section aria-label="Anagrafica" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Anagrafica</h2>
        <Card className="p-5">
          <dl className="grid gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Partita IVA" value={supplier.vatNumber} />
            <DetailItem label="Email" value={formatText(supplier.email)} />
            <DetailItem label="Telefono" value={formatText(supplier.phone)} />
            <DetailItem
              label="Indirizzo"
              value={formatText(address)}
              className="sm:col-span-2 lg:col-span-3"
            />
            <DetailItem label="Creato il" value={formatInstant(supplier.createdAt)} />
            <DetailItem label="Aggiornato il" value={formatInstant(supplier.updatedAt)} />
          </dl>
        </Card>
      </section>

      <section aria-label="Contatti" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Contatti</h2>
        {supplier.contacts.length === 0 ? (
          <EmptyState
            icon={<IconSearchEmpty className="size-8" />}
            title="Nessun contatto registrato"
            description="Il fornitore non ha ancora contatti in anagrafica."
          />
        ) : (
          <Card className="overflow-hidden">
            <div className="relative overflow-x-auto">
              <table className="min-w-full text-sm">
                <caption className="sr-only">Contatti del fornitore</caption>
                <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Nome
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Email
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Telefono
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Ruolo
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Primario
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {supplier.contacts.map((contact) => (
                    <tr key={contact.id} className="border-t border-border">
                      <td className="px-4 py-3 font-medium text-text">{contact.fullName}</td>
                      <td className="px-4 py-3 text-text-muted">{contact.email}</td>
                      <td className="px-4 py-3 text-text-muted">{formatText(contact.phone)}</td>
                      <td className="px-4 py-3 text-text-muted">{formatText(contact.jobTitle)}</td>
                      <td className="px-4 py-3 text-text-muted">
                        {contact.primaryContact ? 'Sì' : 'No'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        )}
      </section>
    </div>
  );
}
