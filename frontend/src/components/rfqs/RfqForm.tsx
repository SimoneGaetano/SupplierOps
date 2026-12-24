import { useState } from 'react';
import { Controller, useFieldArray, useForm } from 'react-hook-form';

import type { CreateRfqRequest, RfqLineRequest } from '../../api/types';
import { applyServerFieldErrors, shouldShowSummary } from '../../lib/formErrors';
import { parseDecimal } from '../../lib/numbers';
import { Button, LinkButton } from '../ui/Button';
import { Field } from '../ui/Field';
import { IconMinus, IconPlus } from '../ui/icons';
import { Input, Select, Textarea } from '../ui/Input';
import { ProblemAlert } from '../ui/ProblemAlert';

export interface RfqFormValues {
  title: string;
  description: string;
  dueDate: string;
  lines: { productId: string; quantity: string; note: string }[];
  suppliers: string[];
}

export interface RfqProductOption {
  id: string;
  label: string;
}

export interface RfqSupplierOption {
  id: string;
  name: string;
  active: boolean;
}

interface RfqFormProps {
  initialValues: RfqFormValues;
  /** Prodotti selezionabili: quelli attivi, più gli eventuali prodotti già in riga non più attivi. */
  productOptions: RfqProductOption[];
  /** Fornitori selezionabili: quelli attivi, più gli eventuali invitati non più attivi. */
  supplierOptions: RfqSupplierOption[];
  submitLabel: string;
  onSubmit: (request: CreateRfqRequest) => Promise<void>;
  onCancelTo: string;
}

/** Percorsi dei campi che hanno un posto sotto il quale mostrare l'errore del server. */
function acceptsServerField(path: string): boolean {
  return (
    path === 'title' ||
    path === 'description' ||
    path === 'dueDate' ||
    path === 'suppliers' ||
    /^lines\.\d+\.(productId|quantity|note)$/.test(path)
  );
}

/**
 * Modulo di una richiesta di offerta, usato sia per la creazione sia per la modifica della bozza.
 *
 * Le righe stanno in un `useFieldArray` (aggiungi/rimuovi) e i fornitori invitati sono caselle di
 * controllo: un fornitore si invita più volte? No — l'elenco è un insieme di identificativi. La
 * quantità si digita con la virgola o con il punto e si invia sempre come numero con il punto.
 * Gli errori del server (`errors[]`) vengono riportati sotto i campi corrispondenti; quelli che non
 * corrispondono a un campo restano nel riepilogo.
 */
export function RfqForm({
  initialValues,
  productOptions,
  supplierOptions,
  submitLabel,
  onSubmit,
  onCancelTo,
}: RfqFormProps) {
  const [summaryError, setSummaryError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RfqFormValues>({ defaultValues: initialValues });
  const { fields, append, remove } = useFieldArray({ control, name: 'lines' });

  const submit = handleSubmit(async (values) => {
    setSummaryError(null);
    const lines: RfqLineRequest[] = [];
    let invalid = false;
    values.lines.forEach((line, index) => {
      const quantity = parseDecimal(line.quantity);
      if (quantity === null || quantity <= 0) {
        setError(`lines.${index}.quantity`, {
          type: 'validate',
          message: 'La quantità deve essere un numero maggiore di zero',
        });
        invalid = true;
        return;
      }
      lines.push({
        productId: line.productId,
        quantity,
        note: line.note.trim() === '' ? null : line.note.trim(),
      });
    });
    if (invalid) {
      return;
    }
    setPending(true);
    try {
      await onSubmit({
        title: values.title.trim(),
        description: values.description.trim() === '' ? null : values.description.trim(),
        dueDate: values.dueDate === '' ? null : values.dueDate,
        lines,
        suppliers: values.suppliers,
      });
    } catch (error) {
      const unmatched = applyServerFieldErrors(error, setError, acceptsServerField);
      if (shouldShowSummary(error, unmatched)) {
        setSummaryError(error);
      }
    } finally {
      setPending(false);
    }
  });

  const busy = pending;
  return (
    <form className="space-y-6" onSubmit={(event) => void submit(event)} noValidate>
      <section aria-label="Dati della richiesta" className="space-y-4">
        <Field htmlFor="rfq-title" label="Titolo" error={errors.title?.message}>
          <Input
            id="rfq-title"
            aria-invalid={errors.title ? true : undefined}
            aria-describedby={errors.title ? 'rfq-title-error' : undefined}
            {...register('title', {
              required: 'Il titolo è obbligatorio',
              maxLength: { value: 200, message: 'Il titolo non può superare 200 caratteri' },
            })}
          />
        </Field>
        <Field htmlFor="rfq-description" label="Descrizione" error={errors.description?.message}>
          <Textarea
            id="rfq-description"
            aria-invalid={errors.description ? true : undefined}
            aria-describedby={errors.description ? 'rfq-description-error' : undefined}
            {...register('description', {
              maxLength: { value: 2000, message: 'La descrizione non può superare 2000 caratteri' },
            })}
          />
        </Field>
        <Field
          htmlFor="rfq-due-date"
          label="Scadenza per le offerte"
          error={errors.dueDate?.message}
          hint="Obbligatoria all'invio; in bozza può mancare."
          className="max-w-xs"
        >
          <Input
            id="rfq-due-date"
            type="date"
            aria-invalid={errors.dueDate ? true : undefined}
            aria-describedby={errors.dueDate ? 'rfq-due-date-error' : undefined}
            {...register('dueDate')}
          />
        </Field>
      </section>
      <section aria-label="Righe della richiesta" className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-sm font-semibold text-text">Righe richieste</h2>
          <Button
            variant="secondary"
            size="sm"
            onClick={() => append({ productId: '', quantity: '', note: '' })}
          >
            <IconPlus className="size-4" />
            Aggiungi riga
          </Button>
        </div>
        <div className="space-y-3">
          {fields.map((field, index) => {
            const lineErrors = errors.lines?.[index];
            const productId = `rfq-line-${index}-product`;
            const quantityId = `rfq-line-${index}-quantity`;
            const noteId = `rfq-line-${index}-note`;
            return (
              <fieldset
                key={field.id}
                className="rounded-xl border border-border bg-surface p-4"
                aria-label={`Riga ${index + 1}`}
              >
                <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_minmax(0,1.5fr)_auto]">
                  <Field
                    htmlFor={productId}
                    label="Prodotto"
                    error={lineErrors?.productId?.message}
                  >
                    <Select
                      id={productId}
                      aria-invalid={lineErrors?.productId ? true : undefined}
                      aria-describedby={lineErrors?.productId ? `${productId}-error` : undefined}
                      {...register(`lines.${index}.productId`, {
                        required: 'Il prodotto è obbligatorio',
                      })}
                    >
                      <option value="">Scegli un prodotto…</option>
                      {productOptions.map((option) => (
                        <option key={option.id} value={option.id}>
                          {option.label}
                        </option>
                      ))}
                    </Select>
                  </Field>
                  <Field
                    htmlFor={quantityId}
                    label="Quantità"
                    error={lineErrors?.quantity?.message}
                  >
                    <Input
                      id={quantityId}
                      inputMode="decimal"
                      aria-invalid={lineErrors?.quantity ? true : undefined}
                      aria-describedby={lineErrors?.quantity ? `${quantityId}-error` : undefined}
                      {...register(`lines.${index}.quantity`, {
                        required: 'La quantità è obbligatoria',
                        validate: (value) => {
                          const parsed = parseDecimal(value);
                          return parsed !== null && parsed > 0
                            ? true
                            : 'La quantità deve essere un numero maggiore di zero';
                        },
                      })}
                    />
                  </Field>
                  <Field
                    htmlFor={noteId}
                    label="Nota (facoltativa)"
                    error={lineErrors?.note?.message}
                  >
                    <Input
                      id={noteId}
                      aria-invalid={lineErrors?.note ? true : undefined}
                      aria-describedby={lineErrors?.note ? `${noteId}-error` : undefined}
                      {...register(`lines.${index}.note`, {
                        maxLength: {
                          value: 500,
                          message: 'La nota non può superare 500 caratteri',
                        },
                      })}
                    />
                  </Field>
                  <div className="flex items-end pb-1">
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => remove(index)}
                      disabled={fields.length <= 1}
                      title={
                        fields.length <= 1
                          ? 'Serve almeno una riga'
                          : `Rimuovi la riga ${index + 1}`
                      }
                      aria-label={`Rimuovi la riga ${index + 1}`}
                    >
                      <IconMinus className="size-4" />
                      Rimuovi
                    </Button>
                  </div>
                </div>
              </fieldset>
            );
          })}
        </div>
      </section>

      <section aria-label="Fornitori invitati" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Fornitori invitati</h2>
        <Controller
          control={control}
          name="suppliers"
          render={({ field }) => (
            <fieldset
              aria-describedby={errors.suppliers ? 'rfq-suppliers-error' : undefined}
              className="rounded-xl border border-border bg-surface p-4"
            >
              <legend className="sr-only">Fornitori invitati</legend>
              {supplierOptions.length === 0 ? (
                <p className="text-sm text-text-muted">
                  Nessun fornitore attivo in anagrafica: l&apos;invio richiede almeno un fornitore
                  invitato attivo.
                </p>
              ) : (
                <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
                  {supplierOptions.map((supplier) => {
                    const checked = field.value.includes(supplier.id);
                    return (
                      <label
                        key={supplier.id}
                        className="flex items-start gap-2 rounded-lg px-1 py-1 text-sm text-text"
                      >
                        <input
                          type="checkbox"
                          className="mt-0.5 size-4 shrink-0"
                          checked={checked}
                          onChange={(event) =>
                            field.onChange(
                              event.target.checked
                                ? [...field.value, supplier.id]
                                : field.value.filter((id) => id !== supplier.id),
                            )
                          }
                        />
                        <span>
                          {supplier.name}
                          {!supplier.active && (
                            <span className="ml-1 text-xs text-text-muted">(non attivo)</span>
                          )}
                        </span>
                      </label>
                    );
                  })}
                </div>
              )}
              {errors.suppliers?.message && (
                <p id="rfq-suppliers-error" className="mt-2 text-xs text-danger">
                  {errors.suppliers.message}
                </p>
              )}
            </fieldset>
          )}
        />
        <p className="text-xs text-text-muted">
          Solo i fornitori attivi possono essere invitati; per inviare la richiesta ne serve almeno
          uno.
        </p>
      </section>

      {summaryError !== null && (
        <ProblemAlert error={summaryError} title="Impossibile salvare la richiesta di offerta" />
      )}

      <div className="flex flex-wrap items-center gap-2">
        <Button type="submit" variant="primary" disabled={busy}>
          {busy ? 'Salvataggio in corso…' : submitLabel}
        </Button>
        <LinkButton to={onCancelTo} variant="secondary">
          Annulla
        </LinkButton>
      </div>
    </form>
  );
}
