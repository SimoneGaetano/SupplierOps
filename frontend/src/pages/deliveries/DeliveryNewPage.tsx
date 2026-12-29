import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';

import { createDelivery, getOrder } from '../../api/endpoints';
import type { DeliveryLineRequest } from '../../api/types';
import { HorizontalBar } from '../../components/charts/HorizontalBar';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { Field } from '../../components/ui/Field';
import { IconInfo } from '../../components/ui/icons';
import { Input, Textarea } from '../../components/ui/Input';
import { BackLink, PageHeader } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { formatQuantity } from '../../lib/format';
import { parseDecimal } from '../../lib/numbers';

/**
 * Registrazione di una consegna su un ordine approvato.
 *
 * Per ogni riga dell'ordine si indica la quantità arrivata **con questa consegna**: il residuo
 * (`ordinata − ricevuta`) è mostrato come aiuto, ma il limite vero lo applica il server (quantità
 * cumulata mai oltre l'ordinata, `409 quantity_exceeds_ordered`). Le righe lasciate vuote non
 * vengono inviate: una consegna parziale indica solo ciò che è arrivato. Le righe già ricevute
 * interamente (residuo zero) non hanno campi da compilare e non vengono inviate. L'adempimento
 * dell'ordine non è un campo del modulo: lo ricava il server dalle quantità.
 */
export function DeliveryNewPage() {
  const { orderId = '' } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [quantities, setQuantities] = useState<Record<string, string>>({});
  const [lineNotes, setLineNotes] = useState<Record<string, string>>({});
  const [note, setNote] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [serverError, setServerError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);

  const query = useQuery({
    queryKey: ['order', orderId],
    queryFn: () => getOrder(orderId),
    enabled: orderId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/orders">Ordini</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare l'ordine"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const order = query.data;

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    setServerError(null);
    const lines: DeliveryLineRequest[] = [];
    let invalid = false;
    for (const line of order.lines) {
      if (line.quantityOrdered - line.quantityReceived <= 0) {
        // Riga già ricevuta interamente: non c'è nulla da consegnare.
        continue;
      }
      const raw = (quantities[line.id] ?? '').trim();
      if (raw === '') {
        continue;
      }
      const quantity = parseDecimal(raw);
      if (quantity === null || quantity <= 0) {
        invalid = true;
        continue;
      }
      const lineNote = (lineNotes[line.id] ?? '').trim();
      lines.push({
        purchaseOrderLineId: line.id,
        quantity,
        note: lineNote === '' ? null : lineNote,
      });
    }
    if (invalid) {
      setFormError('Le quantità devono essere numeri maggiori di zero (virgola o punto).');
      return;
    }
    if (lines.length === 0) {
      setFormError('Indica la quantità arrivata per almeno una riga.');
      return;
    }
    setPending(true);
    try {
      const created = await createDelivery(orderId, {
        lines,
        note: note.trim() === '' ? null : note.trim(),
      });
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['order', orderId] }),
        queryClient.invalidateQueries({ queryKey: ['orders'] }),
        queryClient.invalidateQueries({ queryKey: ['order-deliveries', orderId] }),
        queryClient.invalidateQueries({ queryKey: ['order-incidents', orderId] }),
      ]);
      navigate(`/deliveries/${created.id}`);
    } catch (error) {
      setServerError(error);
    } finally {
      setPending(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to={`/orders/${order.id}`}>Ordine {order.number}</BackLink>
        <PageHeader
          title="Registra consegna"
          description="Indica le quantità arrivate con questa consegna: le righe lasciate vuote non vengono inviate."
        />
      </div>

      {order.status !== 'APPROVED' ? (
        <Alert tone="warning" icon={<IconInfo className="size-5" />} title="Ordine non approvato">
          <p>
            Le consegne si registrano solo su un ordine approvato: questo ordine è in stato{' '}
            {order.status}.
          </p>
        </Alert>
      ) : (
        <form className="space-y-6" onSubmit={(event) => void submit(event)} noValidate>
          <Card className="overflow-hidden">
            <div className="relative overflow-x-auto">
              <table className="min-w-full text-sm">
                <caption className="sr-only">Righe dell&apos;ordine da consegnare</caption>
                <thead className="bg-surface-muted text-left text-xs tracking-wide text-text-muted uppercase">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Prodotto
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Ordinata
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Ricevuta
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Residuo
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Quantità consegnata
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Nota riga
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {order.lines.map((line) => {
                    const residual = line.quantityOrdered - line.quantityReceived;
                    const fullyReceived = residual <= 0;
                    return (
                      <tr key={line.id} className="border-t border-border">
                        <td className="px-4 py-3">
                          <span className="block font-mono text-xs text-text-muted">
                            {line.sku}
                          </span>
                          <span className="font-medium text-text">{line.description}</span>
                          <span className="block text-xs text-text-muted">
                            {line.unitOfMeasure}
                          </span>
                          {fullyReceived && (
                            <span className="block text-xs text-text-muted">
                              Già ricevuta interamente
                            </span>
                          )}
                        </td>
                        <td className="px-4 py-3 text-text tabular-nums">
                          {formatQuantity(line.quantityOrdered)}
                        </td>
                        <td className="px-4 py-3 text-text tabular-nums">
                          {formatQuantity(line.quantityReceived)}
                          <HorizontalBar
                            compact
                            className="mt-1.5 w-20"
                            label={`${line.description}: quantità ricevuta`}
                            ratio={
                              line.quantityOrdered > 0
                                ? line.quantityReceived / line.quantityOrdered
                                : null
                            }
                            text={`${formatQuantity(line.quantityReceived)} / ${formatQuantity(line.quantityOrdered)}`}
                            tone={
                              fullyReceived
                                ? 'success'
                                : line.quantityReceived > 0
                                  ? 'warning'
                                  : 'neutral'
                            }
                          />
                        </td>
                        <td className="px-4 py-3 text-text tabular-nums">
                          {formatQuantity(residual)}
                        </td>
                        <td className="px-4 py-3">
                          {fullyReceived ? (
                            <span className="text-xs text-text-muted">Niente da consegnare</span>
                          ) : (
                            <Input
                              id={`delivery-qty-${line.id}`}
                              aria-label="Quantità"
                              inputMode="decimal"
                              className="w-28"
                              value={quantities[line.id] ?? ''}
                              onChange={(event) =>
                                setQuantities((current) => ({
                                  ...current,
                                  [line.id]: event.target.value,
                                }))
                              }
                            />
                          )}
                        </td>
                        <td className="px-4 py-3">
                          {fullyReceived ? (
                            <span className="text-xs text-text-muted">—</span>
                          ) : (
                            <Input
                              id={`delivery-note-${line.id}`}
                              aria-label="Nota riga"
                              value={lineNotes[line.id] ?? ''}
                              onChange={(event) =>
                                setLineNotes((current) => ({
                                  ...current,
                                  [line.id]: event.target.value,
                                }))
                              }
                            />
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </Card>

          <Field
            htmlFor="delivery-note"
            label="Nota della consegna (facoltativa)"
            className="max-w-xl"
          >
            <Textarea
              id="delivery-note"
              value={note}
              onChange={(event) => setNote(event.target.value)}
            />
          </Field>

          {formError !== null && (
            <Alert tone="danger" title="Consegna non valida">
              <p>{formError}</p>
            </Alert>
          )}
          {serverError !== null && (
            <ProblemAlert error={serverError} title="Impossibile registrare la consegna" />
          )}

          <p className="text-xs text-text-muted">
            La quantità cumulata per riga non può superare quella ordinata: l&apos;adempimento
            dell&apos;ordine lo ricava il server dalle quantità.
          </p>

          <div className="flex flex-wrap items-center gap-2">
            <Button type="submit" variant="primary" disabled={pending}>
              {pending ? 'Registrazione in corso…' : 'Registra consegna'}
            </Button>
            <Button
              variant="secondary"
              onClick={() => navigate(`/orders/${order.id}`)}
              disabled={pending}
            >
              Annulla
            </Button>
          </div>
        </form>
      )}
    </div>
  );
}
