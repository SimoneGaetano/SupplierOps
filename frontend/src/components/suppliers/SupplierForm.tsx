import { useState } from 'react';
import { useForm } from 'react-hook-form';

import { applyServerFieldErrors, shouldShowSummary } from '../../lib/formErrors';
import { Button, LinkButton } from '../ui/Button';
import { Field } from '../ui/Field';
import { Input } from '../ui/Input';
import { ProblemAlert } from '../ui/ProblemAlert';

export interface SupplierFormValues {
  name: string;
  vatNumber: string;
  email: string;
  phone: string;
  addressLine: string;
  city: string;
  postalCode: string;
  countryCode: string;
  /** Stato di attività: esiste solo in modifica (`showActive`); in creazione il fornitore nasce attivo. */
  active: boolean;
}

interface SupplierFormProps {
  initialValues: SupplierFormValues;
  submitLabel: string;
  onSubmit: (values: SupplierFormValues) => Promise<void>;
  onCancelTo: string;
  /** In modifica mostra la casella «Fornitore attivo» dentro il modulo, con gli altri campi. */
  showActive?: boolean;
}

function acceptsServerField(path: string): boolean {
  return [
    'name',
    'vatNumber',
    'email',
    'phone',
    'addressLine',
    'city',
    'postalCode',
    'countryCode',
  ].includes(path);
}

/**
 * Modulo dell'anagrafica fornitore, usato in creazione e in modifica.
 *
 * La partita IVA ammette lettere, cifre e spazi (4–40 caratteri): il server la normalizza (spazi
 * rimossi, maiuscolo) e un duplicato risponde `409 supplier_vat_already_exists`. In **creazione** i
 * campi facoltativi vuoti viaggiano come `null` (lo fa la pagina chiamante); in **modifica** la
 * pagina li manda come stringa vuota, che il `PATCH` del server traduce in `null`: è il modo per
 * svuotare un recapito. Lo stato di attività, in modifica, è un campo del modulo come gli altri:
 * così segue il caricamento del fornitore e non resta stantio cambiando indirizzo. Gli errori del
 * server arrivano sotto i campi corrispondenti; gli altri restano nel riepilogo.
 */
export function SupplierForm({
  initialValues,
  submitLabel,
  onSubmit,
  onCancelTo,
  showActive = false,
}: SupplierFormProps) {
  const [summaryError, setSummaryError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<SupplierFormValues>({ defaultValues: initialValues });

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
        <Field htmlFor="supplier-name" label="Ragione sociale" error={errors.name?.message}>
          <Input
            id="supplier-name"
            aria-invalid={errors.name ? true : undefined}
            aria-describedby={errors.name ? 'supplier-name-error' : undefined}
            {...register('name', {
              required: 'Il nome è obbligatorio',
              validate: (value) => value.trim() !== '' || 'Il nome non può essere vuoto',
              maxLength: { value: 150, message: 'Il nome non può superare 150 caratteri' },
            })}
          />
        </Field>
        <Field htmlFor="supplier-vat" label="Partita IVA" error={errors.vatNumber?.message}>
          <Input
            id="supplier-vat"
            aria-invalid={errors.vatNumber ? true : undefined}
            aria-describedby={errors.vatNumber ? 'supplier-vat-error' : undefined}
            {...register('vatNumber', {
              required: 'La partita IVA è obbligatoria',
              pattern: {
                value: /^(?=.*[A-Za-z0-9])[A-Za-z0-9 ]{4,40}$/,
                message:
                  'La partita IVA deve contenere da 4 a 40 caratteri tra lettere, cifre e spazi',
              },
            })}
          />
        </Field>
        <Field htmlFor="supplier-email" label="Email" error={errors.email?.message}>
          <Input
            id="supplier-email"
            type="email"
            aria-invalid={errors.email ? true : undefined}
            aria-describedby={errors.email ? 'supplier-email-error' : undefined}
            {...register('email', {
              pattern: { value: /^[^\s@]+@[^\s@]+\.[^\s@]+$/, message: "L'email non è valida" },
            })}
          />
        </Field>
        <Field htmlFor="supplier-phone" label="Telefono" error={errors.phone?.message}>
          <Input
            id="supplier-phone"
            aria-invalid={errors.phone ? true : undefined}
            aria-describedby={errors.phone ? 'supplier-phone-error' : undefined}
            {...register('phone', {
              maxLength: { value: 40, message: 'Il telefono non può superare 40 caratteri' },
            })}
          />
        </Field>
        <Field
          htmlFor="supplier-address"
          label="Indirizzo"
          error={errors.addressLine?.message}
          className="md:col-span-2"
        >
          <Input
            id="supplier-address"
            aria-invalid={errors.addressLine ? true : undefined}
            aria-describedby={errors.addressLine ? 'supplier-address-error' : undefined}
            {...register('addressLine', {
              maxLength: { value: 200, message: "L'indirizzo non può superare 200 caratteri" },
            })}
          />
        </Field>
        <Field htmlFor="supplier-city" label="Città" error={errors.city?.message}>
          <Input
            id="supplier-city"
            aria-invalid={errors.city ? true : undefined}
            aria-describedby={errors.city ? 'supplier-city-error' : undefined}
            {...register('city', {
              maxLength: { value: 100, message: 'La città non può superare 100 caratteri' },
            })}
          />
        </Field>
        <Field
          htmlFor="supplier-postal-code"
          label="Codice postale"
          error={errors.postalCode?.message}
        >
          <Input
            id="supplier-postal-code"
            aria-invalid={errors.postalCode ? true : undefined}
            aria-describedby={errors.postalCode ? 'supplier-postal-code-error' : undefined}
            {...register('postalCode', {
              maxLength: { value: 20, message: 'Il codice postale non può superare 20 caratteri' },
            })}
          />
        </Field>
        <Field
          htmlFor="supplier-country"
          label="Codice paese (ISO 3166-1 alpha-2)"
          error={errors.countryCode?.message}
          className="max-w-xs"
        >
          <Input
            id="supplier-country"
            aria-invalid={errors.countryCode ? true : undefined}
            aria-describedby={errors.countryCode ? 'supplier-country-error' : undefined}
            {...register('countryCode', {
              required: 'Il codice paese è obbligatorio',
              pattern: {
                value: /^[A-Za-z]{2}$/,
                message: 'Il codice paese deve avere 2 lettere (ISO 3166-1 alpha-2)',
              },
            })}
          />
        </Field>
      </div>

      {showActive && (
        <label className="flex items-center gap-2 text-sm text-text">
          <input type="checkbox" className="size-4" {...register('active')} />
          Fornitore attivo
        </label>
      )}

      {summaryError !== null && (
        <ProblemAlert error={summaryError} title="Impossibile salvare il fornitore" />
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
