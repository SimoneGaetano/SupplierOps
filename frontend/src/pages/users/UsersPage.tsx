import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';

import { listUsers, updateUser } from '../../api/endpoints';
import type { UserResponse, UserRole } from '../../api/types';
import { usePermissions } from '../../auth/usePermissions';
import { Alert } from '../../components/ui/Alert';
import { Badge } from '../../components/ui/Badge';
import { Button, LinkButton } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { EmptyState } from '../../components/ui/EmptyState';
import { Field } from '../../components/ui/Field';
import { IconClose, IconInfo, IconPlus, IconSearchEmpty } from '../../components/ui/icons';
import { Input, Select } from '../../components/ui/Input';
import { PageHeader } from '../../components/ui/PageHeader';
import { Pagination } from '../../components/ui/Pagination';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { TableSkeleton } from '../../components/ui/Skeleton';
import { StatusBadge } from '../../components/ui/StatusBadge';
import { formatInstant } from '../../lib/format';
import { USER_ROLES } from '../../lib/status';
import { useDebouncedValue } from '../../lib/useDebouncedValue';
import { useDefaultPageSize } from '../../preferences/useUserPreferences';

/**
 * Elenco utenti e modifica di ruoli e stato di attività, riservati agli amministratori.
 *
 * La voce «Utenti» della barra laterale e il collegamento nelle impostazioni compaiono solo a chi
 * ha il ruolo ADMIN. A chi arriva qui con un altro ruolo la pagina non chiede nulla al server: lo
 * dice e basta, perché l'API risponderebbe `403 access_denied`. La modifica si apre in una
 * finestra (`role="dialog"`, chiusa da Esc) e invia `PATCH /api/v1/users/{id}` con ruoli e stato;
 * disattivare un utente chiede una conferma. Le regole dell'amministratore (niente
 * auto-disattivazione, mai zero amministratori attivi) vivono sul server e tornano come
 * `self_deactivation_forbidden` e `last_admin_protected`.
 */
export function UsersPage() {
  const { isAdmin } = usePermissions();
  const pageSize = useDefaultPageSize();
  const queryClient = useQueryClient();
  const [qInput, setQInput] = useState('');
  const q = useDebouncedValue(qInput.trim(), 300);
  const [sort, setSort] = useState('email,asc');
  const [page, setPage] = useState(0);

  const [editing, setEditing] = useState<UserResponse | null>(null);
  const [roles, setRoles] = useState<UserRole[]>([]);
  const [active, setActive] = useState(true);
  const [formError, setFormError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const [confirmingDeactivation, setConfirmingDeactivation] = useState(false);

  useEffect(() => {
    setPage(0);
  }, [q, sort, pageSize]);

  const query = useQuery({
    queryKey: ['users', { page, q, sort, pageSize }],
    queryFn: () => listUsers({ page, size: pageSize, sort, q: q || undefined }),
    enabled: isAdmin,
  });

  const closeEdit = () => {
    setEditing(null);
    setConfirmingDeactivation(false);
  };

  // Esc chiude la finestra di modifica; con la conferma di disattivazione aperta decide quella.
  useEffect(() => {
    if (editing === null || pending || confirmingDeactivation) {
      return;
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        closeEdit();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [editing, pending, confirmingDeactivation]);

  const startEdit = (user: UserResponse) => {
    setEditing(user);
    setRoles(user.roles as UserRole[]);
    setActive(user.active);
    setFormError(null);
    setActionError(null);
    setConfirmingDeactivation(false);
  };

  const toggleRole = (role: UserRole) => {
    setRoles((current) =>
      current.includes(role) ? current.filter((value) => value !== role) : [...current, role],
    );
  };

  const persist = async () => {
    if (!editing) {
      return;
    }
    if (roles.length === 0) {
      setFormError('Assegnare almeno un ruolo');
      return;
    }
    setFormError(null);
    setActionError(null);
    setPending(true);
    setConfirmingDeactivation(false);
    try {
      await updateUser(editing.id, { roles, active });
      setEditing(null);
      await queryClient.invalidateQueries({ queryKey: ['users'] });
    } catch (error) {
      setActionError(error);
    } finally {
      setPending(false);
    }
  };

  const save = () => {
    if (!editing) {
      return;
    }
    if (roles.length === 0) {
      setFormError('Assegnare almeno un ruolo');
      return;
    }
    // Disattivare un utente toglie l'accesso: si chiede conferma prima di mandare il PATCH.
    if (editing.active && !active) {
      setConfirmingDeactivation(true);
      return;
    }
    void persist();
  };

  if (!isAdmin) {
    return (
      <div className="space-y-6">
        <PageHeader
          title="Utenti"
          description="Gestione di utenti, ruoli e attivazione, riservata agli amministratori."
        />
        <Alert
          tone="warning"
          icon={<IconInfo className="size-5" />}
          title="Riservato agli amministratori"
        >
          <p>
            La gestione degli utenti è riservata a chi ha il ruolo amministratore. La pagina non
            chiede dati al server: eventuali chiamate dirette a{' '}
            <code className="font-mono">/api/v1/users</code> rispondono{' '}
            <code className="font-mono">403 access_denied</code>.
          </p>
        </Alert>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="Utenti"
        description="Gestione di utenti, ruoli e attivazione, riservata agli amministratori."
        badge={query.data && <Badge tone="neutral">{query.data.totalElements} totali</Badge>}
        actions={
          isAdmin && (
            <LinkButton to="/users/new" variant="primary" size="sm">
              <IconPlus className="size-4" />
              Nuovo utente
            </LinkButton>
          )
        }
      />

      <Card className="p-4">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
          <Field htmlFor="users-q" label="Cerca per email o nome" className="md:col-span-2">
            <Input
              id="users-q"
              type="search"
              value={qInput}
              placeholder="Email, nome…"
              onChange={(event) => setQInput(event.target.value)}
            />
          </Field>
          <Field htmlFor="users-sort" label="Ordina per">
            <Select id="users-sort" value={sort} onChange={(event) => setSort(event.target.value)}>
              <option value="email,asc">Email (A–Z)</option>
              <option value="email,desc">Email (Z–A)</option>
              <option value="fullName,asc">Nome (A–Z)</option>
              <option value="createdAt,desc">Più recenti</option>
              <option value="active,desc">Attivi prima</option>
            </Select>
          </Field>
        </div>
      </Card>

      {editing !== null && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-night/60 px-4 backdrop-blur-sm">
          <div
            className="absolute inset-0"
            onClick={() => {
              if (!pending) {
                closeEdit();
              }
            }}
            aria-hidden="true"
          />
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="edit-user-title"
            className="relative w-full max-w-lg rounded-xl border border-border bg-surface p-5 shadow-2xl"
          >
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 id="edit-user-title" className="text-base font-semibold text-text">
                  Modifica utente
                </h2>
                <p className="mt-0.5 font-mono text-xs text-text-muted">{editing.email}</p>
              </div>
              <button
                type="button"
                onClick={closeEdit}
                disabled={pending}
                aria-label="Chiudi la finestra di modifica"
                className="rounded-lg border border-border bg-surface p-1.5 text-text-muted hover:bg-surface-muted hover:text-text"
              >
                <IconClose className="size-4" />
              </button>
            </div>

            <fieldset className="mt-4 space-y-2">
              <legend className="text-xs font-medium text-text-muted">Ruoli</legend>
              <div className="flex flex-wrap gap-4">
                {USER_ROLES.map((role) => (
                  <label key={role} className="flex items-center gap-2 text-sm text-text">
                    <input
                      type="checkbox"
                      className="size-4"
                      checked={roles.includes(role)}
                      onChange={() => toggleRole(role)}
                    />
                    <span className="font-mono text-xs">{role}</span>
                  </label>
                ))}
              </div>
            </fieldset>

            <label className="mt-4 flex items-center gap-2 text-sm text-text">
              <input
                type="checkbox"
                className="size-4"
                checked={active}
                onChange={(event) => setActive(event.target.checked)}
              />
              Attivo
            </label>

            {formError !== null && (
              <p role="alert" className="mt-3 text-xs text-danger">
                {formError}
              </p>
            )}
            {actionError !== null && (
              <div className="mt-3">
                <ProblemAlert error={actionError} title="Modifica non riuscita" />
              </div>
            )}

            <div className="mt-5 flex flex-wrap items-center justify-end gap-2">
              <Button variant="secondary" onClick={closeEdit} disabled={pending}>
                Annulla
              </Button>
              <Button variant="primary" onClick={save} disabled={pending}>
                {pending ? 'Salvataggio in corso…' : 'Salva modifiche'}
              </Button>
            </div>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={confirmingDeactivation}
        title="Disattivare l'utente?"
        message={`${editing?.email ?? ''} non potrà più accedere e le sue sessioni verranno chiuse. L'account resta visibile e si può riattivare.`}
        confirmLabel="Disattiva utente"
        cancelLabel="Non disattivare"
        pending={pending}
        onConfirm={() => void persist()}
        onClose={() => setConfirmingDeactivation(false)}
      />

      {query.isError && (
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare gli utenti"
          onRetry={() => void query.refetch()}
        />
      )}
      {query.isLoading && <TableSkeleton />}

      {query.data && (
        <>
          {query.data.content.length === 0 ? (
            <EmptyState
              icon={<IconSearchEmpty className="size-8" />}
              title="Nessun utente trovato"
              description={
                q !== ''
                  ? 'Non ci sono utenti che corrispondono al filtro.'
                  : 'Non ci sono ancora utenti.'
              }
              actionLabel={q !== '' ? 'Rimuovi il filtro' : undefined}
              onAction={q !== '' ? () => setQInput('') : undefined}
            />
          ) : (
            <Card className="overflow-hidden">
              <div className="relative overflow-x-auto">
                <table className="min-w-full text-sm">
                  <caption className="sr-only">Elenco utenti</caption>
                  <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Nome
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Email
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Ruoli
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Stato
                      </th>
                      <th scope="col" className="px-4 py-3 font-medium">
                        Creato il
                      </th>
                      <th scope="col" className="px-4 py-3">
                        <span className="sr-only">Azioni</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {query.data.content.map((user) => (
                      <tr key={user.id} className="border-t border-border">
                        <td className="px-4 py-3 font-medium text-text">{user.fullName}</td>
                        <td className="px-4 py-3 text-text-muted">{user.email}</td>
                        <td className="px-4 py-3 font-mono text-xs text-text-muted">
                          {user.roles.join(', ')}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge active={user.active} />
                        </td>
                        <td className="px-4 py-3 text-text-muted">
                          {formatInstant(user.createdAt)}
                        </td>
                        <td className="px-4 py-3 text-right">
                          {isAdmin && (
                            <Button
                              size="sm"
                              variant="secondary"
                              aria-label={`Modifica ${user.email}`}
                              onClick={() => startEdit(user)}
                            >
                              Modifica
                            </Button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Card>
          )}
          <Pagination
            page={query.data.page}
            totalPages={query.data.totalPages}
            totalElements={query.data.totalElements}
            onChange={setPage}
          />
        </>
      )}
    </div>
  );
}
