import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';

import { createUser } from '../../api/endpoints';
import type { UserRole } from '../../api/types';
import { Button, LinkButton } from '../../components/ui/Button';
import { Field } from '../../components/ui/Field';
import { Input } from '../../components/ui/Input';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { PasswordInput } from '../../components/ui/PasswordInput';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { applyServerFieldErrors, shouldShowSummary } from '../../lib/formErrors';
import { USER_ROLES } from '../../lib/status';

interface UserFormValues {
  email: string;
  fullName: string;
  password: string;
  roles: UserRole[];
}

function acceptsServerField(path: string): boolean {
  return path === 'email' || path === 'fullName' || path === 'password' || path === 'roles';
}

/**
 * Creazione di un utente da parte di un amministratore: email, nome, password iniziale (almeno 12
 * caratteri, la stessa policy del cambio password) e almeno un ruolo. L'email viene normalizzata in
 * minuscolo dal server; un'email già usata risponde `409 email_already_exists` e una password
 * debole `400 weak_password`, entrambi mostrati col codice vero.
 */
export function UserNewPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [summaryError, setSummaryError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<UserFormValues>({
    defaultValues: { email: '', fullName: '', password: '', roles: [] },
  });

  const submit = handleSubmit(async (values) => {
    setSummaryError(null);
    setPending(true);
    try {
      await createUser({
        email: values.email.trim(),
        fullName: values.fullName.trim(),
        password: values.password,
        roles: values.roles,
      });
      await queryClient.invalidateQueries({ queryKey: ['users'] });
      navigate('/users');
    } catch (error) {
      const unmatched = applyServerFieldErrors(error, setError, acceptsServerField);
      if (shouldShowSummary(error, unmatched)) {
        setSummaryError(error);
      }
    } finally {
      setPending(false);
    }
  });

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/users">Utenti</BackLink>
        <PageHeader
          title="Nuovo utente"
          description="L'utente nasce attivo; la password va comunicata a chi la userà (potrà cambiarla)."
        />
      </div>

      <form className="space-y-6" onSubmit={(event) => void submit(event)} noValidate>
        <div className="grid gap-4 md:grid-cols-2">
          <Field htmlFor="user-email" label="Email" error={errors.email?.message}>
            <Input
              id="user-email"
              type="email"
              aria-invalid={errors.email ? true : undefined}
              aria-describedby={errors.email ? 'user-email-error' : undefined}
              {...register('email', {
                required: "L'email è obbligatoria",
                pattern: { value: /^\S+@\S+\.\S+$/, message: "L'email non è valida" },
              })}
            />
          </Field>
          <Field htmlFor="user-full-name" label="Nome e cognome" error={errors.fullName?.message}>
            <Input
              id="user-full-name"
              aria-invalid={errors.fullName ? true : undefined}
              aria-describedby={errors.fullName ? 'user-full-name-error' : undefined}
              {...register('fullName', {
                required: 'Il nome è obbligatorio',
                maxLength: { value: 150, message: 'Il nome non può superare 150 caratteri' },
              })}
            />
          </Field>
          <Field
            htmlFor="user-password"
            label="Password iniziale"
            error={errors.password?.message}
            hint="Almeno 12 caratteri, nessun requisito di composizione."
            className="md:col-span-2"
          >
            <PasswordInput
              id="user-password"
              autoComplete="new-password"
              aria-invalid={errors.password ? true : undefined}
              aria-describedby={errors.password ? 'user-password-error' : undefined}
              {...register('password', {
                required: 'La password è obbligatoria',
                minLength: {
                  value: 12,
                  message: 'La password deve contenere tra 12 e 128 caratteri',
                },
                maxLength: {
                  value: 128,
                  message: 'La password deve contenere tra 12 e 128 caratteri',
                },
              })}
            />
          </Field>
        </div>

        <Controller
          control={control}
          name="roles"
          rules={{
            validate: (value) => value.length > 0 || 'Assegnare almeno un ruolo',
          }}
          render={({ field }) => (
            <fieldset
              aria-describedby={errors.roles ? 'user-roles-error' : undefined}
              className="space-y-2"
            >
              <legend className="text-xs font-medium text-text-muted">Ruoli</legend>
              <div className="flex flex-wrap gap-4">
                {USER_ROLES.map((role) => {
                  const checked = field.value.includes(role);
                  return (
                    <label key={role} className="flex items-center gap-2 text-sm text-text">
                      <input
                        type="checkbox"
                        className="size-4"
                        checked={checked}
                        onChange={(event) =>
                          field.onChange(
                            event.target.checked
                              ? [...field.value, role]
                              : field.value.filter((value) => value !== role),
                          )
                        }
                      />
                      <span className="font-mono text-xs">{role}</span>
                    </label>
                  );
                })}
              </div>
              {errors.roles?.message && (
                <p id="user-roles-error" className="text-xs text-danger">
                  {errors.roles.message}
                </p>
              )}
            </fieldset>
          )}
        />

        {summaryError !== null && (
          <ProblemAlert error={summaryError} title="Impossibile creare l'utente" />
        )}

        <div className="flex flex-wrap items-center gap-2">
          <Button type="submit" variant="primary" disabled={pending}>
            {pending ? 'Creazione in corso…' : 'Crea utente'}
          </Button>
          <LinkButton to="/users" variant="secondary">
            Annulla
          </LinkButton>
        </div>
      </form>
    </div>
  );
}
