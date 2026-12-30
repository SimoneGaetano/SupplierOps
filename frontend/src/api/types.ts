/**
 * Tipi dei DTO dell'API, scritti a mano e allineati ai record Java.
 *
 * Le date di business (`LocalDate`, per esempio `2026-12-31`) e gli istanti (`Instant`, con la `Z`)
 * sono stringhe: la conversione per lo schermo sta in `lib/format.ts`, che tratta i due casi in
 * modo diverso. Gli importi e i rapporti arrivano come numeri JSON.
 */

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ApiFieldError {
  field: string;
  message: string;
}

export interface ProblemDetail {
  status: number;
  title?: string;
  detail?: string;
  code?: string;
  errors?: ApiFieldError[];
}

export interface UserResponse {
  id: string;
  email: string;
  fullName: string;
  active: boolean;
  roles: string[];
  createdAt: string;
}

export interface WebTokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
}

export interface SupplierResponse {
  id: string;
  name: string;
  vatNumber: string;
  email: string | null;
  phone: string | null;
  addressLine: string | null;
  city: string | null;
  postalCode: string | null;
  countryCode: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface SupplierContactResponse {
  id: string;
  fullName: string;
  email: string;
  phone: string | null;
  jobTitle: string | null;
  primaryContact: boolean;
  createdAt: string;
}

export interface SupplierDetailResponse extends SupplierResponse {
  contacts: SupplierContactResponse[];
}

export type UnitOfMeasure = 'PIECE' | 'KG' | 'LITRE' | 'METRE' | 'BOX' | 'PACK';

export interface ProductResponse {
  id: string;
  sku: string;
  name: string;
  description: string | null;
  unitOfMeasure: UnitOfMeasure;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface CountMetricResponse {
  value: number | null;
  numerator: number;
  denominator: number;
}

export interface QuantityMetricResponse {
  value: number | null;
  numerator: number;
  denominator: number;
}

export interface SupplierMetricsResponse {
  onTimeDeliveryRate: CountMetricResponse;
  fillRate: QuantityMetricResponse;
  averageLeadTimeDays: CountMetricResponse;
  incidentRate: CountMetricResponse;
}

export interface SupplierReportResponse {
  supplierId: string;
  supplierName: string;
  metrics: SupplierMetricsResponse;
}

export interface ReportCountsResponse {
  approvedOrders: number;
  completedOrders: number;
  deliveredOrders: number;
  deliveredOrderLines: number;
  incidentsByType: Record<string, number>;
  openIncidents: number;
}

export interface SupplierReportDetailResponse {
  supplierId: string;
  supplierName: string;
  from: string;
  to: string;
  metrics: SupplierMetricsResponse;
  counts: ReportCountsResponse;
}

export type SearchKind = 'SUPPLIER' | 'PRODUCT' | 'RFQ' | 'ORDER' | 'INCIDENT';

export interface SearchItemResponse {
  id: string;
  kind: SearchKind;
  label: string;
  detail: string | null;
  status: string;
}

export interface SearchSectionResponse {
  items: SearchItemResponse[];
  total: number;
}

export interface SearchResponse {
  query: string;
  suppliers: SearchSectionResponse;
  products: SearchSectionResponse;
  rfqs: SearchSectionResponse;
  orders: SearchSectionResponse;
  incidents: SearchSectionResponse;
}

export type SearchSectionKey = 'suppliers' | 'products' | 'rfqs' | 'orders' | 'incidents';

export type RfqStatus = 'DRAFT' | 'SENT' | 'CLOSED' | 'CANCELLED' | 'AWARDED';

export interface RfqResponse {
  id: string;
  number: string;
  title: string;
  status: RfqStatus;
  dueDate: string | null;
  sentAt: string | null;
  closedAt: string | null;
  cancelledAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface RfqLineResponse {
  id: string;
  productId: string;
  sku: string;
  productName: string;
  unitOfMeasure: UnitOfMeasure;
  quantity: number;
  note: string | null;
}

export interface RfqInvitedSupplierResponse {
  supplierId: string;
  supplierName: string;
  active: boolean;
  invitedAt: string;
}

export interface RfqDetailResponse extends RfqResponse {
  description: string | null;
  awardedAt: string | null;
  lines: RfqLineResponse[];
  suppliers: RfqInvitedSupplierResponse[];
}

export interface RfqLineRequest {
  productId: string;
  quantity: number;
  note: string | null;
}

export interface CreateRfqRequest {
  title: string;
  description: string | null;
  dueDate: string | null;
  lines: RfqLineRequest[];
  suppliers: string[];
}

export interface UpdateRfqRequest {
  title: string;
  description: string | null;
  dueDate: string | null;
}

export type OfferStatus = 'DRAFT' | 'SUBMITTED' | 'SELECTED' | 'REJECTED' | 'WITHDRAWN';
export type OfferSource = 'MANUAL' | 'INTAKE';

export interface OfferSummaryResponse {
  id: string;
  rfqId: string;
  supplierId: string;
  supplierName: string;
  status: OfferStatus;
  total: number;
  currency: string;
  validUntil: string | null;
  expired: boolean;
  source: OfferSource;
  submittedAt: string | null;
  selectedAt: string | null;
  rejectedAt: string | null;
  withdrawnAt: string | null;
}

export interface OfferLineResponse {
  id: string;
  rfqLineId: string;
  productId: string;
  sku: string;
  productName: string;
  unitOfMeasure: UnitOfMeasure;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
  leadTimeDays: number;
  note: string | null;
}

export interface OfferDetailResponse {
  id: string;
  rfqId: string;
  rfqNumber: string;
  supplierId: string;
  supplierName: string;
  status: OfferStatus;
  total: number;
  currency: string;
  validUntil: string | null;
  expired: boolean;
  note: string | null;
  source: OfferSource;
  intakeReference: string | null;
  submittedAt: string | null;
  withdrawnAt: string | null;
  selectedAt: string | null;
  rejectedAt: string | null;
  createdAt: string;
  updatedAt: string;
  lines: OfferLineResponse[];
}

export interface CreateOfferRequest {
  supplierId: string;
  currency: string;
  validUntil: string | null;
  note: string | null;
}

export interface UpdateOfferRequest {
  validUntil: string | null;
  note: string | null;
}

export interface OfferLineRequest {
  rfqLineId: string;
  unitPrice: number;
  leadTimeDays: number;
  note: string | null;
}

export interface ComparisonQuote {
  offerId: string;
  unitPrice: number;
  lineTotal: number;
  leadTimeDays: number;
  note: string | null;
}

export interface ComparisonLine {
  rfqLineId: string;
  productId: string;
  sku: string;
  productName: string;
  unitOfMeasure: UnitOfMeasure;
  quantity: number;
  quotes: ComparisonQuote[];
}

export interface ComparisonOffer {
  offerId: string;
  supplierId: string;
  supplierName: string;
  status: OfferStatus;
  total: number;
  currency: string;
  validUntil: string | null;
  expired: boolean;
}

export interface OfferComparisonResponse {
  rfqId: string;
  rfqNumber: string;
  currency: string;
  lines: ComparisonLine[];
  offers: ComparisonOffer[];
}

export type OrderStatus = 'DRAFT' | 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED' | 'CANCELLED';
export type FulfillmentStatus = 'NOT_STARTED' | 'PARTIALLY_RECEIVED' | 'RECEIVED';

export interface OrderSummaryResponse {
  id: string;
  number: string;
  supplierId: string;
  supplierName: string;
  status: OrderStatus;
  fulfillmentStatus: FulfillmentStatus;
  currency: string;
  totalAmount: number;
  createdAt: string;
}

export interface OrderLineResponse {
  id: string;
  offerLineId: string;
  productId: string;
  sku: string;
  description: string;
  unitOfMeasure: UnitOfMeasure;
  unitPrice: number;
  leadTimeDays: number;
  quantityOrdered: number;
  lineTotal: number;
  quantityReceived: number;
}

export interface OrderDetailResponse {
  id: string;
  number: string;
  offerId: string;
  rfqId: string;
  rfqNumber: string;
  supplierId: string;
  supplierName: string;
  status: OrderStatus;
  fulfillmentStatus: FulfillmentStatus;
  currency: string;
  subtotal: number;
  totalAmount: number;
  approvedBy: string | null;
  approvedAt: string | null;
  rejectionReason: string | null;
  cancelledAt: string | null;
  createdAt: string;
  updatedAt: string;
  lines: OrderLineResponse[];
}

export interface DeliveryLineResponse {
  id: string;
  purchaseOrderLineId: string;
  productId: string;
  sku: string;
  description: string;
  unitOfMeasure: UnitOfMeasure;
  quantityDelivered: number;
  note: string | null;
}

export interface DeliveryDetailResponse {
  id: string;
  orderId: string;
  orderNumber: string;
  deliveredAt: string;
  receivedBy: string;
  note: string | null;
  createdAt: string;
  lines: DeliveryLineResponse[];
}

export interface DeliverySummaryResponse {
  id: string;
  deliveredAt: string;
  receivedBy: string;
  lineCount: number;
  totalQuantity: number;
  note: string | null;
}

export interface DeliveryLineRequest {
  purchaseOrderLineId: string;
  quantity: number;
  note: string | null;
}

export interface CreateDeliveryRequest {
  lines: DeliveryLineRequest[];
  note: string | null;
}

export type IncidentType =
  'LATE_DELIVERY' | 'SHORT_QUANTITY' | 'DAMAGED_GOODS' | 'WRONG_ITEM' | 'OTHER';

export type IncidentStatus = 'OPEN' | 'RESOLVED' | 'REJECTED';

export interface IncidentSummaryResponse {
  id: string;
  orderId: string;
  orderNumber: string;
  type: IncidentType;
  status: IncidentStatus;
  description: string;
  openedAt: string;
  resolvedAt: string | null;
}

export interface IncidentDetailResponse {
  id: string;
  orderId: string;
  orderNumber: string;
  deliveryId: string | null;
  deliveryLineId: string | null;
  type: IncidentType;
  status: IncidentStatus;
  description: string;
  openedBy: string;
  openedAt: string;
  resolvedBy: string | null;
  resolvedAt: string | null;
  resolutionNote: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateIncidentRequest {
  type: IncidentType;
  description: string;
  deliveryId: string | null;
  deliveryLineId: string | null;
}

export type UserRole = 'ADMIN' | 'PROCUREMENT_MANAGER' | 'BUYER' | 'VIEWER';

export interface CreateUserRequest {
  email: string;
  fullName: string;
  password: string;
  roles: UserRole[];
}

export interface UpdateUserRequest {
  roles?: UserRole[];
  active?: boolean;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

/** Modifica del proprio profilo: l'unico campo modificabile dall'utente è il nome. */
export interface UpdateProfileRequest {
  fullName: string;
}

export type UserTheme = 'LIGHT' | 'DARK' | 'SYSTEM';

/** Preferenze salvate per utente: tema, barra laterale e righe per pagina degli elenchi. */
export interface UserPreferencesResponse {
  theme: UserTheme;
  sidebarCollapsed: boolean;
  defaultPageSize: number;
}

/** Aggiornamento parziale delle preferenze: i campi assenti restano come sono. */
export interface UpdatePreferencesRequest {
  theme?: UserTheme;
  sidebarCollapsed?: boolean;
  defaultPageSize?: number;
}

/**
 * Sessione attiva dell'utente autenticato: la famiglia di refresh token, con l'etichetta del
 * dispositivo. `current` segna la sessione da cui arriva la richiesta. Mai token né hash.
 */
export interface SessionResponse {
  id: string;
  userAgent: string | null;
  createdAt: string;
  lastUsedAt: string;
  expiresAt: string;
  current: boolean;
}

/** Stato del ponte verso n8n: solo se è acceso o spento, nessun indirizzo interno. */
export interface IntakeBridgeStatusResponse {
  enabled: boolean;
}

/** Esito del ponte quando il workflow ha creato (o già creato) la bozza di offerta. */
export interface IntakeBridgeOfferResponse {
  offerId: string;
  status: OfferStatus;
  source: OfferSource;
  rfqNumber: string;
  supplierVatNumber: string;
  lineCount: number;
}

export interface CreateSupplierRequest {
  name: string;
  vatNumber: string;
  email: string | null;
  phone: string | null;
  addressLine: string | null;
  city: string | null;
  postalCode: string | null;
  countryCode: string;
}

export interface UpdateSupplierRequest {
  name?: string;
  vatNumber?: string;
  email?: string | null;
  phone?: string | null;
  addressLine?: string | null;
  city?: string | null;
  postalCode?: string | null;
  countryCode?: string;
  active?: boolean;
}

export interface CreateSupplierContactRequest {
  fullName: string;
  email: string;
  phone: string | null;
  jobTitle: string | null;
  primaryContact: boolean;
}

export interface UpdateSupplierContactRequest {
  fullName?: string;
  email?: string;
  phone?: string | null;
  jobTitle?: string | null;
  primaryContact?: boolean;
}

export interface CreateProductRequest {
  sku: string;
  name: string;
  description: string | null;
  unitOfMeasure: UnitOfMeasure;
}

export interface UpdateProductRequest {
  sku?: string;
  name?: string;
  description?: string | null;
  unitOfMeasure?: UnitOfMeasure;
  active?: boolean;
}

// --- Assistente in sola lettura ---

/** Stato dell'assistente: `false` significa nessun modello configurato su questo ambiente. */
export interface AssistantStatusResponse {
  enabled: boolean;
}

/** Un turno precedente della sessione: la conversazione vive solo in memoria nel browser. */
export interface AssistantChatTurn {
  role: 'user' | 'assistant';
  content: string;
}

export interface AssistantChatRequest {
  message: string;
  history?: AssistantChatTurn[];
}

/** Tipo del documento citato: decide l'icona e l'etichetta del collegamento. */
export type AssistantCitationType =
  'ORDER' | 'RFQ' | 'OFFER' | 'SUPPLIER' | 'PRODUCT' | 'DELIVERY' | 'INCIDENT' | 'REPORT';

/** Documento citato: la rotta è quella dell'interfaccia, già verificata dal server. */
export interface AssistantCitationResponse {
  id: string;
  type: AssistantCitationType;
  label: string;
  href: string;
}

export interface AssistantChatResponse {
  answer: string;
  citations: AssistantCitationResponse[];
  toolCallsUsed: number;
}
