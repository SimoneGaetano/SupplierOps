import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';

import { deleteSupplierContact, getSupplier, updateSupplier } from '../api/endpoints';
import type { SupplierContactResponse } from '../api/types';
import { usePermissions } from '../auth/usePermissions';
import { Button, LinkButton } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { DetailItem } from '../components/ui/DetailItem';
import { EmptyState } from '../components/ui/EmptyState';
import { IconPlus, IconSearchEmpty } from '../components/ui/icons';
import { BackLink } from '../components/ui/PageHeader';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { DetailSkeleton } from '../components/ui/Skeleton';
import { StatusBadge } from '../components/ui/StatusBadge';
import { formatInstant, formatText } from '../lib/format';

/**
 * Dettaglio del fornitore con i contatti (ordinati per nome dall'API).
 *
 * Con `PROCUREMENT_MANAGER` o `BUYER` si modifica l'anagrafica, si disattiva o riattiva con una
 * conferma, si aggiungono e si modificano i contatti e si elimina un contatto (unico dato di
 * dominio cancellabile: è un recapito, non un fatto storico; la conferma passa da un pannello).
 * VIEWER e ADMIN leggono soltanto.
 */
export function SupplierDetailPage() {
  const { supplierId = '' } = useParams();
  const { canWrite } = usePermissions();
  const queryClient = useQueryClient();
  const [contactToDelete, setContactToDelete] = useState<SupplierContactResponse | null>(null);
  const [pending, setPending] = useState(false);
  const [actionError, setActionError] = useState<unknown>(null);
  const [toggleOpen, setToggleOpen] = useState(false);
  const [togglePending, setTogglePending] = useState(false);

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

  const toggleActive = async () => {
    setTogglePending(true);
    setActionError(null);
    try {
      await updateSupplier(supplier.id, { active: !supplier.active });
      setToggleOpen(false);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['supplier', supplier.id] }),
        queryClient.invalidateQueries({ queryKey: ['suppliers'] }),
        queryClient.invalidateQueries({ queryKey: ['suppliers', 'options'] }),
      ]);
    } catch (error) {
      setToggleOpen(false);
      setActionError(error);
    } finally {
      setTogglePending(false);
    }
  };

  const confirmDelete = async () => {
    if (!contactToDelete) {
      return;
    }
    setPending(true);
    setActionError(null);
    try {
      await deleteSupplierContact(supplier.id, contactToDelete.id);
      setContactToDelete(null);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['supplier', supplier.id] }),
        queryClient.invalidateQueries({ queryKey: ['suppliers'] }),
      ]);
    } catch (error) {
      setContactToDelete(null);
      setActionError(error);
    } finally {
      setPending(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/suppliers">Fornitori</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-text">{supplier.name}</h1>
          <StatusBadge active={supplier.active} />
        </div>
        {canWrite && (
          <div className="flex flex-wrap items-center gap-2">
            <LinkButton to={`/suppliers/${supplier.id}/edit`} variant="primary" size="sm">
              Modifica fornitore
            </LinkButton>
            <Button variant="secondary" size="sm" onClick={() => setToggleOpen(true)}>
              {supplier.active ? 'Disattiva fornitore' : 'Riattiva fornitore'}
            </Button>
          </div>
        )}
      </div>

      {actionError !== null && <ProblemAlert error={actionError} title="Operazione non riuscita" />}

      <section aria-label="Anagrafica" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Anagrafica</h2>
        <Card className="p-4 sm:p-5">
          <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Partita IVA" value={supplier.vatNumber} />
            <DetailItem label="Email" value={formatText(supplier.email)} />
            <DetailItem label="Telefono" value={formatText(supplier.phone)} />
            <DetailItem
              label="Indirizzo"
              value={formatText(address)}
              className="md:col-span-2 lg:col-span-3"
            />
            <DetailItem label="Creato il" value={formatInstant(supplier.createdAt)} />
            <DetailItem label="Aggiornato il" value={formatInstant(supplier.updatedAt)} />
          </dl>
        </Card>
      </section>

      <section aria-label="Contatti" className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-sm font-semibold text-text">Contatti</h2>
          {canWrite && (
            <LinkButton to={`/suppliers/${supplier.id}/contacts/new`} variant="secondary" size="sm">
              <IconPlus className="size-4" />
              Aggiungi contatto
            </LinkButton>
          )}
        </div>
        {supplier.contacts.length === 0 ? (
          <EmptyState
            icon={<IconSearchEmpty className="size-8" />}
            title="Nessun contatto registrato"
            description="Il fornitore non ha ancora contatti in anagrafica."
            actionLabel={canWrite ? 'Aggiungi contatto' : undefined}
            to={canWrite ? `/suppliers/${supplier.id}/contacts/new` : undefined}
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
                    {canWrite && (
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    )}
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
                      {canWrite && (
                        <td className="px-4 py-3 text-right">
                          <div className="flex justify-end gap-2">
                            <Link
                              to={`/suppliers/${supplier.id}/contacts/${contact.id}/edit`}
                              className="text-sm font-medium text-primary-ink hover:underline"
                            >
                              Modifica
                            </Link>
                            <Button
                              size="sm"
                              variant="ghost"
                              aria-label={`Elimina ${contact.fullName}`}
                              onClick={() => setContactToDelete(contact)}
                            >
                              Elimina
                            </Button>
                          </div>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        )}
      </section>

      <ConfirmDialog
        open={contactToDelete !== null}
        title="Eliminare il contatto?"
        message={`Il contatto ${contactToDelete?.fullName ?? ''} verrà rimosso dall'anagrafica del fornitore: l'operazione è definitiva.`}
        confirmLabel="Elimina contatto"
        cancelLabel="Non eliminare"
        pending={pending}
        onConfirm={() => void confirmDelete()}
        onClose={() => setContactToDelete(null)}
      />

      <ConfirmDialog
        open={toggleOpen}
        title={supplier.active ? 'Disattivare il fornitore?' : 'Riattivare il fornitore?'}
        message={
          supplier.active
            ? `${supplier.name} resterà leggibile e modificabile, ma non sarà più invitabile in nuove richieste di offerta né selezionabile in nuove offerte.`
            : `${supplier.name} tornerà disponibile per nuove richieste di offerta e nuove offerte.`
        }
        confirmLabel={supplier.active ? 'Disattiva fornitore' : 'Riattiva fornitore'}
        cancelLabel="Annulla"
        pending={togglePending}
        onConfirm={() => void toggleActive()}
        onClose={() => setToggleOpen(false)}
      />
    </div>
  );
}
