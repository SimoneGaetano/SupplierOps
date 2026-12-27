import type {
  FulfillmentStatus,
  IncidentStatus,
  OfferStatus,
  OrderStatus,
  RfqStatus,
} from '../../api/types';
import {
  FULFILLMENT_STATUS,
  INCIDENT_STATUS,
  OFFER_STATUS,
  ORDER_STATUS,
  RFQ_STATUS,
  type StatusMeta,
} from '../../lib/status';
import { Badge } from './Badge';

function DocumentBadge({ meta }: { meta: StatusMeta }) {
  return <Badge tone={meta.tone}>{meta.label}</Badge>;
}

/** Stato di una richiesta di offerta, in italiano. */
export function RfqStatusBadge({ status }: { status: RfqStatus }) {
  return <DocumentBadge meta={RFQ_STATUS[status]} />;
}

/** Stato di un'offerta, in italiano. */
export function OfferStatusBadge({ status }: { status: OfferStatus }) {
  return <DocumentBadge meta={OFFER_STATUS[status]} />;
}

/** Stato di approvazione di un ordine, in italiano. */
export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  return <DocumentBadge meta={ORDER_STATUS[status]} />;
}

/** Stato di adempimento di un ordine (derivato dalle quantità), in italiano. */
export function FulfillmentStatusBadge({ status }: { status: FulfillmentStatus }) {
  return <DocumentBadge meta={FULFILLMENT_STATUS[status]} />;
}

/** Stato di una contestazione (aperta, risolta o respinta), in italiano. */
export function IncidentStatusBadge({ status }: { status: IncidentStatus }) {
  return <DocumentBadge meta={INCIDENT_STATUS[status]} />;
}
