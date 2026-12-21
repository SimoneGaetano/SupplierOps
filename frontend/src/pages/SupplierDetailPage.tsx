import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router-dom';

import { getSupplier } from '../api/endpoints';
import { ProblemAlert } from '../components/ProblemAlert';
import { StatusBadge } from '../components/StatusBadge';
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
      <div className="space-y-3">
        <Link to="/suppliers" className="text-sm font-medium text-sky-700 hover:underline">
          ← Fornitori
        </Link>
        <ProblemAlert error={query.error} />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <p role="status">Caricamento fornitore…</p>;
  }

  const supplier = query.data;

  return (
    <div className="space-y-6">
      <div>
        <Link to="/suppliers" className="text-sm font-medium text-sky-700 hover:underline">
          ← Fornitori
        </Link>
        <div className="mt-2 flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">{supplier.name}</h1>
          <StatusBadge active={supplier.active} />
        </div>
      </div>

      <dl className="grid gap-3 rounded-xl border border-slate-200 bg-white p-5 text-sm sm:grid-cols-2">
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Partita IVA</dt>
          <dd className="mt-0.5 text-slate-800">{supplier.vatNumber}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Email</dt>
          <dd className="mt-0.5 text-slate-800">{formatText(supplier.email)}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Telefono</dt>
          <dd className="mt-0.5 text-slate-800">{formatText(supplier.phone)}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Indirizzo</dt>
          <dd className="mt-0.5 text-slate-800">
            {formatText(
              [supplier.addressLine, supplier.postalCode, supplier.city, supplier.countryCode]
                .filter((part) => part !== null && part.trim() !== '')
                .join(', '),
            )}
          </dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Creato il</dt>
          <dd className="mt-0.5 text-slate-800">{formatInstant(supplier.createdAt)}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Aggiornato il</dt>
          <dd className="mt-0.5 text-slate-800">{formatInstant(supplier.updatedAt)}</dd>
        </div>
      </dl>

      <section aria-label="Contatti">
        <h2 className="mb-2 text-lg font-semibold text-slate-900">Contatti</h2>
        {supplier.contacts.length === 0 ? (
          <p className="text-sm text-slate-500">Nessun contatto registrato.</p>
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <caption className="sr-only">Contatti del fornitore</caption>
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-4 py-2">Nome</th>
                  <th className="px-4 py-2">Email</th>
                  <th className="px-4 py-2">Telefono</th>
                  <th className="px-4 py-2">Ruolo</th>
                  <th className="px-4 py-2">Primario</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {supplier.contacts.map((contact) => (
                  <tr key={contact.id}>
                    <td className="px-4 py-2 font-medium text-slate-800">{contact.fullName}</td>
                    <td className="px-4 py-2 text-slate-600">{contact.email}</td>
                    <td className="px-4 py-2 text-slate-600">{formatText(contact.phone)}</td>
                    <td className="px-4 py-2 text-slate-600">{formatText(contact.jobTitle)}</td>
                    <td className="px-4 py-2 text-slate-600">
                      {contact.primaryContact ? 'Sì' : 'No'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
