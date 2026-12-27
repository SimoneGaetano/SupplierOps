import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';

import { updateProfile } from '../../api/endpoints';
import { useAuth } from '../../auth/AuthContext';
import { usePermissions } from '../../auth/usePermissions';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { DetailItem } from '../../components/ui/DetailItem';
import { Field } from '../../components/ui/Field';
import { IconInfo } from '../../components/ui/icons';
import { Input } from '../../components/ui/Input';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { formatInstant } from '../../lib/format';
import { describeRoles, permissionSummary } from '../../lib/roles';

/**
 * Profilo: il nome si modifica (`PATCH /api/v1/users/me`), il resto è in sola lettura.
 *
 * Email, ruoli e stato di attivazione li decide l'amministratore: qui si leggono, insieme a una
 * sintesi di ciò che i ruoli permettono davvero. Dopo il salvataggio l'utente in sessione viene
 * sostituito subito, così la barra laterale mostra il nome nuovo senza ricaricare.
 */
export function ProfileSection() {
  const { user, updateCurrentUser } = useAuth();
  const permissions = usePermissions();
  const [fullName, setFullName] = useState(user?.fullName ?? '');
  const [fieldError, setFieldError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [serverError, setServerError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);

  if (!user) {
    return null;
  }

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trimmed = fullName.trim();
    if (trimmed === '') {
      setFieldError('Il nome è obbligatorio');
      return;
    }
    if (trimmed.length > 150) {
      setFieldError('Il nome non può superare 150 caratteri');
      return;
    }
    setFieldError(null);
    setSaved(false);
    setServerError(null);
    setPending(true);
    try {
      const updated = await updateProfile({ fullName: trimmed });
      updateCurrentUser(updated);
      setFullName(updated.fullName);
      setSaved(true);
    } catch (caught) {
      setServerError(caught);
    } finally {
      setPending(false);
    }
  };

  return (
    <section id="profilo" aria-label="Profilo" className="scroll-mt-24 space-y-3">
      <h2 className="text-sm font-semibold text-text">Profilo</h2>
      <Card className="space-y-6 p-4 sm:p-5">
        <form className="max-w-md space-y-4" onSubmit={(event) => void submit(event)} noValidate>
          <Field
            htmlFor="profile-full-name"
            label="Nome e cognome"
            hint="È il nome che compare nella barra laterale."
            error={fieldError ?? undefined}
          >
            <Input
              id="profile-full-name"
              value={fullName}
              autoComplete="name"
              aria-invalid={fieldError ? true : undefined}
              aria-describedby={fieldError ? 'profile-full-name-error' : undefined}
              onChange={(event) => {
                setFullName(event.target.value);
                setSaved(false);
              }}
            />
          </Field>
          <div className="flex flex-wrap items-center gap-2">
            <Button type="submit" variant="primary" size="sm" disabled={pending}>
              {pending ? 'Salvataggio in corso…' : 'Salva modifiche'}
            </Button>
          </div>
        </form>

        {saved && (
          <Alert tone="success" icon={<IconInfo className="size-5" />} title="Nome aggiornato">
            <p>Il nuovo nome è già attivo nell&apos;interfaccia.</p>
          </Alert>
        )}
        {serverError !== null && (
          <ProblemAlert error={serverError} title="Impossibile salvare il nome" />
        )}

        <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
          <DetailItem label="Email" value={user.email} />
          <DetailItem label="Ruoli" value={describeRoles(user.roles)} />
          <DetailItem label="Stato" value={user.active ? 'Attivo' : 'Disattivato'} />
          <DetailItem label="Account creato il" value={formatInstant(user.createdAt)} />
          <div className="md:col-span-2 lg:col-span-3">
            <dt className="text-xs font-medium tracking-wide text-text-muted uppercase">
              Cosa puoi fare
            </dt>
            <dd className="mt-1 text-sm text-text">
              <ul className="list-inside list-disc space-y-1">
                {permissionSummary(permissions).map((line) => (
                  <li key={line}>{line}</li>
                ))}
              </ul>
            </dd>
          </div>
        </dl>

        <p className="text-xs text-text-muted">
          Email, ruoli e stato dell&apos;account si cambiano solo da un amministratore.
        </p>
        {permissions.isAdmin && (
          <p className="text-sm">
            <Link
              to="/users"
              className="font-medium text-primary-ink underline-offset-2 hover:underline"
            >
              Gestione utenti
            </Link>
          </p>
        )}
      </Card>
    </section>
  );
}
