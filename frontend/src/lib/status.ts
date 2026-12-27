import type {
  FulfillmentStatus,
  IncidentStatus,
  IncidentType,
  OfferStatus,
  OrderStatus,
  RfqStatus,
  UnitOfMeasure,
} from '../api/types';

/**
 * Etichette italiane e tono del badge per gli stati dei documenti.
 *
 * I valori degli enum restano quelli dell'API (`DRAFT`, `SENT`, …): qui c'è solo come si leggono
 * a schermo. Il tono accompagna sempre la parola, non la sostituisce.
 */
export type StatusTone = 'neutral' | 'primary' | 'success' | 'warning' | 'danger' | 'info';

export interface StatusMeta {
  label: string;
  tone: StatusTone;
}

export const RFQ_STATUSES: RfqStatus[] = ['DRAFT', 'SENT', 'CLOSED', 'CANCELLED', 'AWARDED'];

export const RFQ_STATUS: Record<RfqStatus, StatusMeta> = {
  DRAFT: { label: 'Bozza', tone: 'neutral' },
  SENT: { label: 'Inviata', tone: 'info' },
  CLOSED: { label: 'Chiusa', tone: 'warning' },
  CANCELLED: { label: 'Annullata', tone: 'danger' },
  AWARDED: { label: 'Aggiudicata', tone: 'success' },
};

export const OFFER_STATUS: Record<OfferStatus, StatusMeta> = {
  DRAFT: { label: 'Bozza', tone: 'neutral' },
  SUBMITTED: { label: 'Presentata', tone: 'info' },
  SELECTED: { label: 'Selezionata', tone: 'success' },
  REJECTED: { label: 'Rifiutata', tone: 'danger' },
  WITHDRAWN: { label: 'Ritirata', tone: 'warning' },
};

export const ORDER_STATUSES: OrderStatus[] = [
  'DRAFT',
  'PENDING_APPROVAL',
  'APPROVED',
  'REJECTED',
  'CANCELLED',
];

export const ORDER_STATUS: Record<OrderStatus, StatusMeta> = {
  DRAFT: { label: 'Bozza', tone: 'neutral' },
  PENDING_APPROVAL: { label: 'In approvazione', tone: 'warning' },
  APPROVED: { label: 'Approvato', tone: 'success' },
  REJECTED: { label: 'Rifiutato', tone: 'danger' },
  CANCELLED: { label: 'Annullato', tone: 'danger' },
};

export const FULFILLMENT_STATUS: Record<FulfillmentStatus, StatusMeta> = {
  NOT_STARTED: { label: 'Non consegnato', tone: 'neutral' },
  PARTIALLY_RECEIVED: { label: 'Parzialmente ricevuto', tone: 'warning' },
  RECEIVED: { label: 'Ricevuto', tone: 'success' },
};

export const OFFER_SOURCE_LABEL: Record<string, string> = {
  MANUAL: 'Manuale',
  INTAKE: 'Da documento',
};

export const INCIDENT_TYPES: IncidentType[] = [
  'LATE_DELIVERY',
  'SHORT_QUANTITY',
  'DAMAGED_GOODS',
  'WRONG_ITEM',
  'OTHER',
];

export const INCIDENT_TYPE: Record<IncidentType, string> = {
  LATE_DELIVERY: 'Ritardo nella consegna',
  SHORT_QUANTITY: 'Quantità mancante',
  DAMAGED_GOODS: 'Merce danneggiata',
  WRONG_ITEM: 'Articolo errato',
  OTHER: 'Altra contestazione',
};

export const INCIDENT_STATUSES: IncidentStatus[] = ['OPEN', 'RESOLVED', 'REJECTED'];

export const INCIDENT_STATUS: Record<IncidentStatus, StatusMeta> = {
  OPEN: { label: 'Aperto', tone: 'warning' },
  RESOLVED: { label: 'Risolto', tone: 'success' },
  REJECTED: { label: 'Respinto', tone: 'danger' },
};

/** I quattro ruoli applicativi, nell'ordine in cui si mostrano nelle caselle di controllo. */
export const USER_ROLES = ['ADMIN', 'PROCUREMENT_MANAGER', 'BUYER', 'VIEWER'] as const;

/** Le unità di misura del catalogo, nell'ordine in cui compaiono nella tendina. */
export const UNIT_OF_MEASURES: UnitOfMeasure[] = ['PIECE', 'KG', 'LITRE', 'METRE', 'BOX', 'PACK'];
