import { useState } from 'react';
import { useForm } from 'react-hook-form';

import type { OfferLineRequest, RfqLineResponse } from '../../api/types';
import { applyServerFieldErrors, shouldShowSummary } from '../../lib/formErrors';
import { formatQuantity } from '../../lib/format';
import { parseDecimal, parseInteger } from '../../lib/numbers';
import { Button, LinkButton } from '../ui/Button';
import { Field } from '../ui/Field';
import { Input, Select, Textarea } from '../ui/Input';
import { ProblemAlert } from '../ui/ProblemAlert';

export interface OfferFormValues {
  supplierId: string;
  validUntil: string;
  note: string;
  lines: { rfqLineId: string; unitPrice: string; leadTimeDays: string; note: string }[];
}

export interface OfferFormSubmission {
  supplierId: string;
  validUntil: string | null;
  note: string | null;
  lines: OfferLineRequest[];
}

export interface OfferSupplierOption {
  id: string;
  label: string;
  disabled?: boolean;
}

interface OfferFormProps {
  /** Righe della richiesta di offerta, nello stesso ordine di `initialValues.lines`. */
  rfqLines: RfqLineResponse[];
  initialValues: OfferFormValues;
  /** Presente nella registrazione da richiesta: sceglie il fornitore che ha risposto. */
  supplierOptions?: OfferSupplierOption[];
  submitLabel: string;
  cancelTo: string;
  onSubmit: (submission: OfferFormSubmission) => Promise<void>;
}

/** Percorsi dei campi che hanno un posto sotto il quale mostrare l'errore del server. */
function acceptsServerField(path: string): boolean {
  return (
    path === 'supplierId' ||
    path === 'validUntil' ||
    path === 'note' ||
    /^lines\.\d+\.(unitPrice|leadTimeDays|note)$/.test(path)
  );
}

/**
 * Modulo di un'offerta: intestazione (fornitore, valuta, validità, nota) e una riga per ogni riga
 * della richiesta di offerta, con prezzo unitario, giorni di consegna e nota.
 *
 * La quantità non si digita: viene dalla riga della richiesta, quindi tutte le offerte della stessa
 * richiesta sono confrontabili. I numeri si scrivono con la virgola o con il punto e si inviano
 * con il punto; i totali non sono nel modulo, li calcola il server. Gli errori del server tornano
 * sotto i campi corrispondenti (`lines[0].unitPrice` → `lines.0.unitPrice`).
 */
export function OfferForm({
  rfqLines,
  initialValues,
  supplierOptions,
  submitLabel,
  cancelTo,
  onSubmit,
}: OfferFormProps) {
  const [summaryError, setSummaryError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<OfferFormValues>({ defaultValues: initialValues });

  const submit = handleSubmit(async (values) => {
    setSummaryError(null);
    const lines: OfferLineRequest[] = [];
    let invalid = false;
    values.lines.forEach((line, index) => {
      const unitPrice = parseDecimal(line.unitPrice);
      const leadTimeDays = parseInteger(line.leadTimeDays);
      if (unitPrice === null || unitPrice <= 0) {
        setError(`lines.${index}.unitPrice`, {
          type: 'validate',
          message: 'Il prezzo unitario deve essere un numero maggiore di zero',
        });
        invalid = true;
      }
      if (leadTimeDays === null) {
        setError(`lines.${index}.leadTimeDays`, {
          type: 'validate',
          message: 'I giorni di consegna devono essere un intero non negativo',
        });
        invalid = true;
      }
      if (unitPrice !== null && unitPrice > 0 && leadTimeDays !== null) {
        lines.push({
          rfqLineId: line.rfqLineId,
          unitPrice,
          leadTimeDays,
          note: line.note.trim() === '' ? null : line.note.trim(),
        });
      }
    });
    if (invalid) {
      return;
    }
    setPending(true);
    try {
      await onSubmit({
        supplierId: values.supplierId,
        validUntil: values.validUntil === '' ? null : values.validUntil,
        note: values.note.trim() === '' ? null : values.note.trim(),
        lines,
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

  return (
    <form className="space-y-6" onSubmit={(event) => void submit(event)} noValidate>
      <section aria-label="Dati dell'offerta" className="space-y-4">
        {supplierOptions && (
          <div className="grid gap-3 sm:grid-cols-2">
            <Field htmlFor="offer-supplier" label="Fornitore" error={errors.supplierId?.message}>
              <Select
                id="offer-supplier"
                aria-invalid={errors.supplierId ? true : undefined}
                aria-describedby={errors.supplierId ? 'offer-supplier-error' : undefined}
                {...register('supplierId', { required: 'Il fornitore è obbligatorio' })}
              >
                <option value="">Scegli il fornitore…</option>
                {supplierOptions.map((option) => (
                  <option key={option.id} value={option.id} disabled={option.disabled}>
                    {option.label}
                  </option>
                ))}
              </Select>
            </Field>
            <Field
              htmlFor="offer-currency"
              label="Valuta"
              hint="Unica valuta ammessa in questa versione."
            >
              <Input id="offer-currency" value="EUR" readOnly aria-readonly="true" />
            </Field>
          </div>
        )}
        <div className="grid gap-3 sm:grid-cols-2">
          <Field
            htmlFor="offer-valid-until"
            label="Validità dell'offerta"
            error={errors.validUntil?.message}
            hint="Obbligatoria per presentare l'offerta; in bozza può mancare."
          >
            <Input
              id="offer-valid-until"
              type="date"
              aria-invalid={errors.validUntil ? true : undefined}
              aria-describedby={errors.validUntil ? 'offer-valid-until-error' : undefined}
              {...register('validUntil')}
            />
          </Field>
        </div>
        <Field htmlFor="offer-note" label="Nota (facoltativa)" error={errors.note?.message}>
          <Textarea
            id="offer-note"
            aria-invalid={errors.note ? true : undefined}
            aria-describedby={errors.note ? 'offer-note-error' : undefined}
            {...register('note', {
              maxLength: { value: 1000, message: 'La nota non può superare 1000 caratteri' },
            })}
          />
        </Field>
      </section>

      <section aria-label="Righe dell'offerta" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Righe dell&apos;offerta</h2>
        <div className="space-y-3">
          {initialValues.lines.map((line, index) => {
            const rfqLine = rfqLines[index];
            const lineErrors = errors.lines?.[index];
            const priceId = `offer-line-${index}-price`;
            const leadId = `offer-line-${index}-lead`;
            const noteId = `offer-line-${index}-note`;
            return (
              <fieldset
                key={line.rfqLineId}
                className="rounded-xl border border-border bg-surface p-4"
                aria-label={`Riga ${index + 1}`}
              >
                <input type="hidden" {...register(`lines.${index}.rfqLineId`)} />
                <div className="mb-3">
                  <p className="font-mono text-xs text-text-muted">{rfqLine.sku}</p>
                  <p className="text-sm font-medium text-text">{rfqLine.productName}</p>
                  <p className="text-xs text-text-muted">
                    Quantità richiesta: {formatQuantity(rfqLine.quantity)} {rfqLine.unitOfMeasure}
                    {rfqLine.note ? ` — ${rfqLine.note}` : ''}
                  </p>
                </div>
                <div className="grid gap-3 sm:grid-cols-3">
                  <Field
                    htmlFor={priceId}
                    label="Prezzo unitario"
                    error={lineErrors?.unitPrice?.message}
                  >
                    <Input
                      id={priceId}
                      inputMode="decimal"
                      aria-invalid={lineErrors?.unitPrice ? true : undefined}
                      aria-describedby={lineErrors?.unitPrice ? `${priceId}-error` : undefined}
                      {...register(`lines.${index}.unitPrice`, {
                        required: 'Il prezzo unitario è obbligatorio',
                        validate: (value) => {
                          const parsed = parseDecimal(value);
                          return parsed !== null && parsed > 0
                            ? true
                            : 'Il prezzo unitario deve essere un numero maggiore di zero';
                        },
                      })}
                    />
                  </Field>
                  <Field
                    htmlFor={leadId}
                    label="Giorni di consegna"
                    error={lineErrors?.leadTimeDays?.message}
                  >
                    <Input
                      id={leadId}
                      inputMode="numeric"
                      aria-invalid={lineErrors?.leadTimeDays ? true : undefined}
                      aria-describedby={lineErrors?.leadTimeDays ? `${leadId}-error` : undefined}
                      {...register(`lines.${index}.leadTimeDays`, {
                        required: 'I giorni di consegna sono obbligatori',
                        validate: (value) =>
                          parseInteger(value) !== null
                            ? true
                            : 'I giorni di consegna devono essere un intero non negativo',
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
                </div>
              </fieldset>
            );
          })}
        </div>
      </section>

      {summaryError !== null && (
        <ProblemAlert error={summaryError} title="Impossibile salvare l'offerta" />
      )}

      <div className="flex flex-wrap items-center gap-2">
        <Button type="submit" variant="primary" disabled={pending}>
          {pending ? 'Salvataggio in corso…' : submitLabel}
        </Button>
        <LinkButton to={cancelTo} variant="secondary">
          Annulla
        </LinkButton>
      </div>
    </form>
  );
}
