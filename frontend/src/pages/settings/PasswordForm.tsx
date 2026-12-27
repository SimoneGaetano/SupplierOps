import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';

import { changePassword } from '../../api/endpoints';
import { useAuth } from '../../auth/AuthContext';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { Field } from '../../components/ui/Field';
import { IconInfo } from '../../components/ui/icons';
import { PasswordInput } from '../../components/ui/PasswordInput';
import { ProblemAlert } from '../../components/ui/ProblemAlert';

interface ChangePasswordValues {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

/**
 * Cambio della propria password: password attuale, nuova (almeno 12 caratteri) e conferma.
 *
 * La conferma è solo una comodità di digitazione: la password attuale la verifica il server
 * (`400 invalid_current_password`) e la lunghezza anche (`400 weak_password`). Se il cambio
 * riesce, il server revoca **tutte** le sessioni: si esce e si torna al login con un avviso di
 * conferma nello stato della navigazione (non nell'indirizzo), che sparisce ricaricando.
 */
export function PasswordForm() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    handleSubmit,
    getValues,
    formState: { errors },
  } = useForm<ChangePasswordValues>({
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  });

  const submit = handleSubmit(async (values) => {
    setServerError(null);
    setPending(true);
    try {
      await changePassword({
        currentPassword: values.currentPassword,
        newPassword: values.newPassword,
      });
      await logout();
      navigate('/login', { replace: true, state: { notice: 'password-changed' } });
    } catch (error) {
      setServerError(error);
    } finally {
      setPending(false);
    }
  });

  const passwordRules = {
    required: 'La nuova password è obbligatoria',
    minLength: { value: 12, message: 'La password deve contenere tra 12 e 128 caratteri' },
    maxLength: { value: 128, message: 'La password deve contenere tra 12 e 128 caratteri' },
  };

  return (
    <form className="max-w-md space-y-4" onSubmit={(event) => void submit(event)} noValidate>
      <Alert
        tone="warning"
        icon={<IconInfo className="size-5" />}
        title="Dopo il cambio tutte le sessioni vengono revocate"
      >
        <p>Compresa questa: per rientrare servirà un nuovo accesso con la password nuova.</p>
      </Alert>

      <Field
        htmlFor="current-password"
        label="Password attuale"
        error={errors.currentPassword?.message}
      >
        <PasswordInput
          id="current-password"
          autoComplete="current-password"
          aria-invalid={errors.currentPassword ? true : undefined}
          aria-describedby={errors.currentPassword ? 'current-password-error' : undefined}
          {...register('currentPassword', {
            required: 'La password attuale è obbligatoria',
          })}
        />
      </Field>
      <Field
        htmlFor="new-password"
        label="Nuova password"
        error={errors.newPassword?.message}
        hint="Almeno 12 caratteri, nessun requisito di composizione."
      >
        <PasswordInput
          id="new-password"
          autoComplete="new-password"
          aria-invalid={errors.newPassword ? true : undefined}
          aria-describedby={errors.newPassword ? 'new-password-error' : undefined}
          {...register('newPassword', passwordRules)}
        />
      </Field>
      <Field
        htmlFor="confirm-password"
        label="Ripeti la nuova password"
        error={errors.confirmPassword?.message}
      >
        <PasswordInput
          id="confirm-password"
          autoComplete="new-password"
          aria-invalid={errors.confirmPassword ? true : undefined}
          aria-describedby={errors.confirmPassword ? 'confirm-password-error' : undefined}
          {...register('confirmPassword', {
            required: 'Ripeti la nuova password',
            validate: (value) =>
              value === getValues('newPassword') || 'Le due password non coincidono',
          })}
        />
      </Field>

      {serverError !== null && (
        <ProblemAlert error={serverError} title="Cambio password non riuscito" />
      )}

      <div className="flex flex-wrap items-center gap-2">
        <Button type="submit" variant="primary" disabled={pending}>
          {pending ? 'Cambio in corso…' : 'Cambia password'}
        </Button>
      </div>
    </form>
  );
}
