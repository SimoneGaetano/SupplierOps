/**
 * Promemoria locale del legame offerta → ordine.
 *
 * L'API non ha una lettura "ordine dell'offerta": l'ordine si crea dall'offerta selezionata e
 * restituisce il proprio identificativo. La pagina ricorda qui gli ordini creati da questo browser,
 * così l'offerta selezionata può offrire il collegamento «Apri ordine». È un dato di comodo, non
 * una fonte di verità: se l'ordine non esiste più, il dettaglio risponde `404 not_found` col codice
 * vero; se l'ordine è stato creato altrove, «Crea ordine» risponde `409 order_already_exists`.
 */

export interface OrderLink {
  id: string;
  number: string;
}

const STORAGE_KEY = 'so-order-links';

type LinkMap = Record<string, OrderLink>;

function readAll(): LinkMap {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return {};
    }
    const parsed: unknown = JSON.parse(raw);
    return parsed && typeof parsed === 'object' ? (parsed as LinkMap) : {};
  } catch {
    return {};
  }
}

function writeAll(map: LinkMap): void {
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(map));
  } catch {
    // Storage non disponibile: il collegamento vale per questa sessione in memoria.
  }
}

/** Ricorda che l'offerta ha prodotto quell'ordine. */
export function rememberOrderLink(offerId: string, link: OrderLink): void {
  const map = readAll();
  map[offerId] = link;
  writeAll(map);
}

/** L'ordine creato da questa offerta, se questo browser lo ricorda. */
export function getOrderLink(offerId: string): OrderLink | null {
  return readAll()[offerId] ?? null;
}
