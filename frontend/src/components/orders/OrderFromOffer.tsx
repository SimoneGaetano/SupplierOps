import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

import { createOrder } from '../../api/endpoints';
import { usePermissions } from '../../auth/usePermissions';
import { getOrderLink, rememberOrderLink, type OrderLink } from '../../lib/orderLinks';
import { Button, LinkButton, type ButtonSize, type ButtonVariant } from '../ui/Button';
import { ProblemAlert } from '../ui/ProblemAlert';

interface OrderFromOfferProps {
  offerId: string;
  variant?: ButtonVariant;
  size?: ButtonSize;
  className?: string;
}

/**
 * Crea l'ordine dall'offerta selezionata, o apre quello già creato.
 *
 * L'ordine nasce solo da un'offerta `SELECTED`: il payload contiene il solo `offerId` e i totali
 * li calcola il server. Dopo la creazione si va al dettaglio dell'ordine e il legame
 * offerta → ordine resta in `localStorage` (vedi `lib/orderLinks.ts`): l'API non ha una lettura
 * «ordine dell'offerta», quindi per un ordine creato altrove il server risponde
 * `409 order_already_exists`, che si mostra col codice vero.
 *
 * Il pulsante compare solo a chi scrive (PROCUREMENT_MANAGER e BUYER): VIEWER e ADMIN leggono.
 */
export function OrderFromOffer({
  offerId,
  variant = 'primary',
  size = 'md',
  className,
}: OrderFromOfferProps) {
  const { canWrite } = usePermissions();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [link, setLink] = useState<OrderLink | null>(() => getOrderLink(offerId));
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<unknown>(null);

  if (link) {
    return (
      <LinkButton to={`/orders/${link.id}`} variant="secondary" size={size} className={className}>
        Apri ordine {link.number}
      </LinkButton>
    );
  }
  if (!canWrite) {
    return null;
  }

  const onCreate = async () => {
    setError(null);
    setPending(true);
    try {
      const created = await createOrder(offerId);
      const orderLink = { id: created.id, number: created.number };
      rememberOrderLink(offerId, orderLink);
      setLink(orderLink);
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
      navigate(`/orders/${created.id}`);
    } catch (caught) {
      setError(caught);
    } finally {
      setPending(false);
    }
  };

  return (
    <div className={className}>
      <Button variant={variant} size={size} onClick={() => void onCreate()} disabled={pending}>
        {pending ? 'Creazione in corso…' : 'Crea ordine'}
      </Button>
      {error !== null && (
        <div className="mt-3">
          <ProblemAlert
            error={error}
            title="Impossibile creare l'ordine"
            onRetry={() => void onCreate()}
          />
        </div>
      )}
    </div>
  );
}
