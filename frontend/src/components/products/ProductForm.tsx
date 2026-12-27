import { useState } from 'react';
import { useForm } from 'react-hook-form';

import type { UnitOfMeasure } from '../../api/types';
import { applyServerFieldErrors, shouldShowSummary } from '../../lib/formErrors';
import { UNIT_OF_MEASURES } from '../../lib/status';
import { Button, LinkButton } from '../ui/Button';
import { Field } from '../ui/Field';
import { Input, Select, Textarea } from '../ui/Input';
import { ProblemAlert } from '../ui/ProblemAlert';

export interface ProductFormValues {
  sku: string;
  name: string;
  description: string;
  unitOfMeasure: UnitOfMeasure;
  /** Stato di attività: esiste solo in modifica (`showActive`); in creazione il prodotto nasce attivo. */
  active: boolean;
}

interface ProductFormProps {
  initialValues: ProductFormValues;
  submitLabel: string;
  onSubmit: (values: ProductFormValues) => Promise<void>;
  onCancelTo: string;
  /** In modifica mostra la casella «Prodotto attivo» dentro il modulo, con gli altri campi. */
  showActive?: boolean;
}

function acceptsServerField(path: string): boolean {
  return ['sku', 'name', 'description', 'unitOfMeasure'].includes(path);
}

/**
 * Modulo di un articolo di catalogo, usato in creazione e in modifica.
 *
 * Lo SKU è la chiave dell'articolo: il server lo salva con spazi esterni rimossi e in maiuscolo e
 * un duplicato risponde `409 product_sku_already_exists` (anche con maiuscole diverse). L'unità di
 * misura è un insieme chiuso (`PIECE`, `KG`, `LITRE`, `METRE`, `BOX`, `PACK`). La descrizione vuota,
 * vuota in creazione parte come `null` (lo fa la pagina); in modifica parte come stringa vuota,
 * che il `PATCH` del server traduce in `null`. Lo stato di attività, in modifica, è un campo del
 * modulo come gli altri: non resta stantio cambiando articolo.
 */
export function ProductForm({
  initialValues,
  submitLabel,
  onSubmit,
  onCancelTo,
  showActive = false,
}: ProductFormProps) {
  const [summaryError, setSummaryError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<ProductFormValues>({ defaultValues: initialValues });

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
        <Field htmlFor="product-sku" label="SKU" error={errors.sku?.message}>
          <Input
            id="product-sku"
            aria-invalid={errors.sku ? true : undefined}
            aria-describedby={errors.sku ? 'product-sku-error' : undefined}
            {...register('sku', {
              required: 'Lo SKU è obbligatorio',
              validate: (value) => value.trim() !== '' || 'Lo SKU non può essere vuoto',
              maxLength: { value: 64, message: 'Lo SKU non può superare 64 caratteri' },
            })}
          />
        </Field>
        <Field htmlFor="product-name" label="Nome" error={errors.name?.message}>
          <Input
            id="product-name"
            aria-invalid={errors.name ? true : undefined}
            aria-describedby={errors.name ? 'product-name-error' : undefined}
            {...register('name', {
              required: 'Il nome è obbligatorio',
              validate: (value) => value.trim() !== '' || 'Il nome non può essere vuoto',
              maxLength: { value: 150, message: 'Il nome non può superare 150 caratteri' },
            })}
          />
        </Field>
        <Field
          htmlFor="product-unit"
          label="Unità di misura"
          error={errors.unitOfMeasure?.message}
          className="max-w-xs"
        >
          <Select
            id="product-unit"
            aria-invalid={errors.unitOfMeasure ? true : undefined}
            aria-describedby={errors.unitOfMeasure ? 'product-unit-error' : undefined}
            {...register('unitOfMeasure', { required: "L'unità di misura è obbligatoria" })}
          >
            {UNIT_OF_MEASURES.map((unit) => (
              <option key={unit} value={unit}>
                {unit}
              </option>
            ))}
          </Select>
        </Field>
        <Field
          htmlFor="product-description"
          label="Descrizione (facoltativa)"
          error={errors.description?.message}
          className="md:col-span-2"
        >
          <Textarea
            id="product-description"
            aria-invalid={errors.description ? true : undefined}
            aria-describedby={errors.description ? 'product-description-error' : undefined}
            {...register('description', {
              maxLength: { value: 1000, message: 'La descrizione non può superare 1000 caratteri' },
            })}
          />
        </Field>
      </div>

      {showActive && (
        <label className="flex items-center gap-2 text-sm text-text">
          <input type="checkbox" className="size-4" {...register('active')} />
          Prodotto attivo
        </label>
      )}

      {summaryError !== null && (
        <ProblemAlert error={summaryError} title="Impossibile salvare il prodotto" />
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
