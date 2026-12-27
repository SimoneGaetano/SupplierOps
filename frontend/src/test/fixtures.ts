import type {
  DeliveryDetailResponse,
  DeliverySummaryResponse,
  IncidentDetailResponse,
  IncidentSummaryResponse,
  OfferDetailResponse,
  OfferSummaryResponse,
  OrderDetailResponse,
  OrderSummaryResponse,
  PageResponse,
  ProductResponse,
  RfqDetailResponse,
  RfqResponse,
  SupplierContactResponse,
  SupplierDetailResponse,
  SupplierResponse,
  UserResponse,
} from '../api/types';

/** Dati di prova coerenti con i DTO dell'API: ogni test parte da qui e cambia solo ciò che serve. */

export const RFQ_ID = 'rfq-1';
export const OFFER_ID = 'offer-1';
export const ORDER_ID = 'order-1';
export const DELIVERY_ID = 'delivery-1';
export const INCIDENT_ID = 'incident-1';

export function pageOf<T>(content: T[]): PageResponse<T> {
  return {
    content,
    page: 0,
    size: 10,
    totalElements: content.length,
    totalPages: content.length === 0 ? 0 : 1,
  };
}

export function rfqResponse(overrides: Partial<RfqResponse> = {}): RfqResponse {
  return {
    id: RFQ_ID,
    number: 'RFQ-2026-000001',
    title: 'Materiale di consumo',
    status: 'DRAFT',
    dueDate: '2026-12-31',
    sentAt: null,
    closedAt: null,
    cancelledAt: null,
    createdAt: '2026-12-01T09:00:00Z',
    updatedAt: '2026-12-01T09:00:00Z',
    ...overrides,
  };
}

export function rfqDetail(overrides: Partial<RfqDetailResponse> = {}): RfqDetailResponse {
  return {
    ...rfqResponse(overrides),
    description: 'Richiesta di prova',
    awardedAt: null,
    lines: [
      {
        id: 'rfq-line-1',
        productId: 'product-1',
        sku: 'DEMO-001',
        productName: 'Guanti da lavoro',
        unitOfMeasure: 'PACK',
        quantity: 10,
        note: null,
      },
      {
        id: 'rfq-line-2',
        productId: 'product-2',
        sku: 'DEMO-002',
        productName: 'Rondelle M8',
        unitOfMeasure: 'PIECE',
        quantity: 100,
        note: 'Zincate',
      },
    ],
    suppliers: [
      {
        supplierId: 'supplier-1',
        supplierName: 'Forniture Gamma S.r.l.',
        active: true,
        invitedAt: '2026-12-01T09:00:00Z',
      },
    ],
    ...overrides,
  };
}

export function offerSummary(overrides: Partial<OfferSummaryResponse> = {}): OfferSummaryResponse {
  return {
    id: OFFER_ID,
    rfqId: RFQ_ID,
    supplierId: 'supplier-1',
    supplierName: 'Forniture Gamma S.r.l.',
    status: 'SUBMITTED',
    total: 1250.5,
    currency: 'EUR',
    validUntil: '2026-12-31',
    expired: false,
    source: 'MANUAL',
    submittedAt: '2026-12-02T10:00:00Z',
    selectedAt: null,
    rejectedAt: null,
    withdrawnAt: null,
    ...overrides,
  };
}

export function offerDetail(overrides: Partial<OfferDetailResponse> = {}): OfferDetailResponse {
  return {
    ...offerSummary(overrides),
    rfqNumber: 'RFQ-2026-000001',
    note: 'Consegna franco destino',
    intakeReference: null,
    createdAt: '2026-12-02T09:00:00Z',
    updatedAt: '2026-12-02T09:00:00Z',
    lines: [
      {
        id: 'offer-line-1',
        rfqLineId: 'rfq-line-1',
        productId: 'product-1',
        sku: 'DEMO-001',
        productName: 'Guanti da lavoro',
        unitOfMeasure: 'PACK',
        quantity: 10,
        unitPrice: 25,
        lineTotal: 250,
        leadTimeDays: 5,
        note: null,
      },
      {
        id: 'offer-line-2',
        rfqLineId: 'rfq-line-2',
        productId: 'product-2',
        sku: 'DEMO-002',
        productName: 'Rondelle M8',
        unitOfMeasure: 'PIECE',
        quantity: 100,
        unitPrice: 10.005,
        lineTotal: 1000.5,
        leadTimeDays: 7,
        note: null,
      },
    ],
    ...overrides,
  };
}

export function orderSummary(overrides: Partial<OrderSummaryResponse> = {}): OrderSummaryResponse {
  return {
    id: ORDER_ID,
    number: 'PO-2026-000001',
    supplierId: 'supplier-1',
    supplierName: 'Forniture Gamma S.r.l.',
    status: 'DRAFT',
    fulfillmentStatus: 'NOT_STARTED',
    currency: 'EUR',
    totalAmount: 1250.5,
    createdAt: '2026-12-03T09:00:00Z',
    ...overrides,
  };
}

export function orderDetail(overrides: Partial<OrderDetailResponse> = {}): OrderDetailResponse {
  return {
    ...orderSummary(overrides),
    offerId: OFFER_ID,
    rfqId: RFQ_ID,
    rfqNumber: 'RFQ-2026-000001',
    subtotal: 1250.5,
    totalAmount: 1250.5,
    approvedBy: null,
    approvedAt: null,
    rejectionReason: null,
    cancelledAt: null,
    updatedAt: '2026-12-03T09:00:00Z',
    lines: [
      {
        id: 'order-line-1',
        offerLineId: 'offer-line-1',
        productId: 'product-1',
        sku: 'DEMO-001',
        description: 'Guanti da lavoro',
        unitOfMeasure: 'PACK',
        unitPrice: 25,
        leadTimeDays: 5,
        quantityOrdered: 10,
        lineTotal: 250,
        quantityReceived: 0,
      },
      {
        id: 'order-line-2',
        offerLineId: 'offer-line-2',
        productId: 'product-2',
        sku: 'DEMO-002',
        description: 'Rondelle M8',
        unitOfMeasure: 'PIECE',
        unitPrice: 10.005,
        leadTimeDays: 7,
        quantityOrdered: 100,
        lineTotal: 1000.5,
        quantityReceived: 40,
      },
    ],
    ...overrides,
  };
}

export function product(overrides: Partial<ProductResponse> = {}): ProductResponse {
  return {
    id: 'product-1',
    sku: 'DEMO-001',
    name: 'Guanti da lavoro',
    description: null,
    unitOfMeasure: 'PACK',
    active: true,
    createdAt: '2026-11-01T09:00:00Z',
    updatedAt: '2026-11-01T09:00:00Z',
    ...overrides,
  };
}

export function supplier(overrides: Partial<SupplierResponse> = {}): SupplierResponse {
  return {
    id: 'supplier-1',
    name: 'Forniture Gamma S.r.l.',
    vatNumber: 'IT11111111111',
    email: null,
    phone: null,
    addressLine: null,
    city: 'Milano',
    postalCode: null,
    countryCode: 'IT',
    active: true,
    createdAt: '2026-11-01T09:00:00Z',
    updatedAt: '2026-11-01T09:00:00Z',
    ...overrides,
  };
}

export function supplierContact(
  overrides: Partial<SupplierContactResponse> = {},
): SupplierContactResponse {
  return {
    id: 'contact-1',
    fullName: 'Giulia Bianchi',
    email: 'giulia.bianchi@gamma.example',
    phone: '+39 02 1234567',
    jobTitle: 'Responsabile vendite',
    primaryContact: true,
    createdAt: '2026-11-01T09:00:00Z',
    ...overrides,
  };
}

export function supplierDetail(
  overrides: Partial<SupplierDetailResponse> = {},
): SupplierDetailResponse {
  return {
    ...supplier(overrides),
    contacts: [supplierContact()],
    ...overrides,
  };
}

export function user(overrides: Partial<UserResponse> = {}): UserResponse {
  return {
    id: 'u2',
    email: 'pm1@demo.supplierops.example',
    fullName: 'Paola Manager',
    active: true,
    roles: ['PROCUREMENT_MANAGER'],
    createdAt: '2026-11-01T09:00:00Z',
    ...overrides,
  };
}

export function deliverySummary(
  overrides: Partial<DeliverySummaryResponse> = {},
): DeliverySummaryResponse {
  return {
    id: DELIVERY_ID,
    deliveredAt: '2026-12-05T10:00:00Z',
    receivedBy: 'u1',
    lineCount: 1,
    totalQuantity: 6,
    note: 'Consegna parziale',
    ...overrides,
  };
}

export function deliveryDetail(
  overrides: Partial<DeliveryDetailResponse> = {},
): DeliveryDetailResponse {
  return {
    id: DELIVERY_ID,
    orderId: ORDER_ID,
    orderNumber: 'PO-2026-000001',
    deliveredAt: '2026-12-05T10:00:00Z',
    receivedBy: 'u1',
    note: 'Consegna parziale',
    createdAt: '2026-12-05T10:00:00Z',
    lines: [
      {
        id: 'delivery-line-1',
        purchaseOrderLineId: 'order-line-1',
        productId: 'product-1',
        sku: 'DEMO-001',
        description: 'Guanti da lavoro',
        unitOfMeasure: 'PACK',
        quantityDelivered: 6,
        note: null,
      },
    ],
    ...overrides,
  };
}

export function incidentSummary(
  overrides: Partial<IncidentSummaryResponse> = {},
): IncidentSummaryResponse {
  return {
    id: INCIDENT_ID,
    orderId: ORDER_ID,
    orderNumber: 'PO-2026-000001',
    type: 'LATE_DELIVERY',
    status: 'OPEN',
    description: 'Ritardo nella consegna dei guanti',
    openedAt: '2026-12-06T09:00:00Z',
    resolvedAt: null,
    ...overrides,
  };
}

export function incidentDetail(
  overrides: Partial<IncidentDetailResponse> = {},
): IncidentDetailResponse {
  return {
    ...incidentSummary(overrides),
    deliveryId: DELIVERY_ID,
    deliveryLineId: null,
    openedBy: 'u1',
    resolvedBy: null,
    resolutionNote: null,
    createdAt: '2026-12-06T09:00:00Z',
    updatedAt: '2026-12-06T09:00:00Z',
    ...overrides,
  };
}
