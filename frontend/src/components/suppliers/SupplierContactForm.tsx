import { useState } from 'react';
import { useForm } from 'react-hook-form';

import { applyServerFieldErrors, shouldShowSummary } from '../../lib/formErrors';
import { Button, LinkButton } from '../ui/Button';
import { Field } from '../ui/Field';
import { Input } from '../ui/Input';
import { ProblemAlert } from '../ui/ProblemAlert';

export interface SupplierContactFormValues {
  fullName: string;
  email: string;
  phone: string;
  jobTitle: string;
  primaryContact: boolean;
}

interface SupplierContactFormProps {
  initialValues: SupplierContactFormValues;
  submitLabel: string;
  onSubmit: (values: SupplierContactFormValues) => Promise<void>;
  onCancelTo: string;
}

function acceptsServerField(path: string): boolean {
  return ['fullName', 'email', 'phone', 'jobTitle', 'primaryContact'].includes(path);
}

/**
 * Modulo di un contatto del fornitore, usato in creazione e in modifica.
 *
 * Nome ed email sono obbligatori (un contatto senza recapito non serve); telefono e ruolo sono
 * facoltativi. La casella «Contatto primario» non deve essere gestita a mano: impostarla toglie il
 * flag al primario precedente, lato server (al più un primario per fornitore).
 */
export function SupplierContactForm({
  initialValues,
  submitLabel,
  onSubmit,
  onCancelTo,
}: SupplierContactFormProps) {
  const [summaryError, setSummaryError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<SupplierContactFormValues>({ defaultValues: initialValues });

  const submit = handleSubmit(async (values) => {
    setSummaryError(null);
    setPending(true);
    try {
      await onSubmit(values);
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
    <form className="space-y-6" onSubmit={(event) => void submit(event)} noValidate>
      <div className="grid gap-4 md:grid-cols-2">
        <Field htmlFor="contact-full-name" label="Nome e cognome" error={errors.fullName?.message}>
          <Input
            id="contact-full-name"
            aria-invalid={errors.fullName ? true : undefined}
            aria-describedby={errors.fullName ? 'contact-full-name-error' : undefined}
            {...register('fullName', {
              required: 'Il nome del contatto è obbligatorio',
              validate: (value) =>
                value.trim() !== '' || 'Il nome del contatto non può essere vuoto',
              maxLength: {
                value: 150,
                message: 'Il nome del contatto non può superare 150 caratteri',
              },
            })}
          />
        </Field>
        <Field htmlFor="contact-email" label="Email" error={errors.email?.message}>
          <Input
            id="contact-email"
            type="email"
            aria-invalid={errors.email ? true : undefined}
            aria-describedby={errors.email ? 'contact-email-error' : undefined}
            {...register('email', {
              required: "L'email del contatto è obbligatoria",
              pattern: { value: /^[^\s@]+@[^\s@]+\.[^\s@]+$/, message: "L'email non è valida" },
            })}
          />
        </Field>
        <Field htmlFor="contact-phone" label="Telefono" error={errors.phone?.message}>
          <Input
            id="contact-phone"
            aria-invalid={errors.phone ? true : undefined}
            aria-describedby={errors.phone ? 'contact-phone-error' : undefined}
            {...register('phone', {
              maxLength: { value: 40, message: 'Il telefono non può superare 40 caratteri' },
            })}
          />
        </Field>
        <Field htmlFor="contact-job-title" label="Ruolo" error={errors.jobTitle?.message}>
          <Input
            id="contact-job-title"
            aria-invalid={errors.jobTitle ? true : undefined}
            aria-describedby={errors.jobTitle ? 'contact-job-title-error' : undefined}
            {...register('jobTitle', {
              maxLength: { value: 100, message: 'Il ruolo non può superare 100 caratteri' },
            })}
          />
        </Field>
      </div>

      <label className="flex items-center gap-2 text-sm text-text">
        <input type="checkbox" className="size-4" {...register('primaryContact')} />
        Contatto primario del fornitore
      </label>
      <p className="text-xs text-text-muted">
        Al più un contatto primario per fornitore: impostarlo toglie il flag al precedente.
      </p>

      {summaryError !== null && (
        <ProblemAlert error={summaryError} title="Impossibile salvare il contatto" />
      )}

      <div className="flex flex-wrap items-center gap-2">
        <Button type="submit" variant="primary" disabled={pending}>
          {pending ? 'Salvataggio in corso…' : submitLabel}
        </Button>
        <LinkButton to={onCancelTo} variant="secondary">
          Annulla
        </LinkButton>
      </div>
    </form>
  );
}
