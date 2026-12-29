import type { FulfillmentStatus, OrderLineResponse } from '../../api/types';
import { HorizontalBar, type ChartTone } from './HorizontalBar';

const TONES: Record<FulfillmentStatus, ChartTone> = {
  NOT_STARTED: 'neutral',
  PARTIALLY_RECEIVED: 'warning',
  RECEIVED: 'success',
};

interface OrderProgressBarProps {
  /** Stato di adempimento dell'ordine: decide il tono della barra. */
  status: FulfillmentStatus;
  lines: Pick<OrderLineResponse, 'quantityOrdered' | 'quantityReceived'>[];
  className?: string;
}

/**
 * Avanzamento complessivo dell'adempimento di un ordine.
 *
 * La misura è il numero di **righe ricevute per intero** sul totale: è la stessa regola con cui il
 * server ricava `RECEIVED` (tutte le righe complete) e non somma quantità di unità di misura
 * diverse. Il tono segue lo stato di adempimento (grigio, ambra, verde) e il testo dice quante
 * righe sono complete; nessuna percentuale viene inventata quando l'ordine non ha righe.
 */
export function OrderProgressBar({ status, lines, className }: OrderProgressBarProps) {
  const total = lines.length;
  const completed = lines.filter(
    (line) => line.quantityOrdered > 0 && line.quantityReceived >= line.quantityOrdered,
  ).length;
  const ratio = total === 0 ? null : completed / total;
  const text = total === 0 ? '—' : `${completed} / ${total} righe completate`;

  return (
    <HorizontalBar
      className={className}
      label="Avanzamento dell'adempimento"
      ratio={ratio}
      text={text}
      tone={TONES[status]}
    />
  );
}
