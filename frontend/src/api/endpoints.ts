import { apiFetch } from './client';
import type {
  AssistantChatRequest,
  AssistantChatResponse,
  AssistantStatusResponse,
  ChangePasswordRequest,
  CreateDeliveryRequest,
  CreateIncidentRequest,
  CreateOfferRequest,
  CreateProductRequest,
  CreateRfqRequest,
  CreateSupplierContactRequest,
  CreateSupplierRequest,
  CreateUserRequest,
  DeliveryDetailResponse,
  DeliverySummaryResponse,
  IncidentDetailResponse,
  IntakeBridgeOfferResponse,
  IntakeBridgeStatusResponse,
  IncidentStatus,
  IncidentSummaryResponse,
  IncidentType,
  OfferComparisonResponse,
  OfferDetailResponse,
  OfferLineRequest,
  OfferSummaryResponse,
  OrderDetailResponse,
  OrderStatus,
  OrderSummaryResponse,
  PageResponse,
  ProductResponse,
  RfqDetailResponse,
  RfqResponse,
  RfqStatus,
  SearchResponse,
  SearchSectionKey,
  SessionResponse,
  SupplierContactResponse,
  SupplierDetailResponse,
  SupplierReportDetailResponse,
  SupplierReportResponse,
  SupplierResponse,
  UpdateOfferRequest,
  UpdatePreferencesRequest,
  UpdateProductRequest,
  UpdateProfileRequest,
  UpdateRfqRequest,
  UpdateSupplierContactRequest,
  UpdateSupplierRequest,
  UpdateUserRequest,
  UserPreferencesResponse,
  UserResponse,
} from './types';

/** Funzioni di chiamata agli endpoint dell'API, una per rotta. */

export function fetchMe(): Promise<UserResponse> {
  return apiFetch<UserResponse>('/api/v1/auth/me');
}

export interface SupplierListParams {
  page: number;
  size: number;
  q?: string;
  active?: boolean;
  sort: string;
}

export function listSuppliers(params: SupplierListParams): Promise<PageResponse<SupplierResponse>> {
  const query = new URLSearchParams();
  query.set('page', String(params.page));
  query.set('size', String(params.size));
  query.set('sort', params.sort);
  if (params.q) {
    query.set('q', params.q);
  }
  if (params.active !== undefined) {
    query.set('active', String(params.active));
  }
  return apiFetch<PageResponse<SupplierResponse>>(`/api/v1/suppliers?${query.toString()}`);
}

export function getSupplier(id: string): Promise<SupplierDetailResponse> {
  return apiFetch<SupplierDetailResponse>(`/api/v1/suppliers/${encodeURIComponent(id)}`);
}

export interface ProductListParams {
  page: number;
  size: number;
  q?: string;
  active?: boolean;
  unitOfMeasure?: string;
  sort: string;
}

export function listProducts(params: ProductListParams): Promise<PageResponse<ProductResponse>> {
  const query = new URLSearchParams();
  query.set('page', String(params.page));
  query.set('size', String(params.size));
  query.set('sort', params.sort);
  if (params.q) {
    query.set('q', params.q);
  }
  if (params.active !== undefined) {
    query.set('active', String(params.active));
  }
  if (params.unitOfMeasure) {
    query.set('unitOfMeasure', params.unitOfMeasure);
  }
  return apiFetch<PageResponse<ProductResponse>>(`/api/v1/products?${query.toString()}`);
}

export function getProduct(id: string): Promise<ProductResponse> {
  return apiFetch<ProductResponse>(`/api/v1/products/${encodeURIComponent(id)}`);
}

export interface ReportListParams {
  page: number;
  size: number;
  sort: string;
  from?: string;
  to?: string;
}

export function listReports(
  params: ReportListParams,
): Promise<PageResponse<SupplierReportResponse>> {
  const query = new URLSearchParams();
  query.set('page', String(params.page));
  query.set('size', String(params.size));
  query.set('sort', params.sort);
  if (params.from) {
    query.set('from', params.from);
  }
  if (params.to) {
    query.set('to', params.to);
  }
  return apiFetch<PageResponse<SupplierReportResponse>>(
    `/api/v1/reports/suppliers?${query.toString()}`,
  );
}

export function getReport(
  supplierId: string,
  from?: string,
  to?: string,
): Promise<SupplierReportDetailResponse> {
  const query = new URLSearchParams();
  if (from) {
    query.set('from', from);
  }
  if (to) {
    query.set('to', to);
  }
  const suffix = query.toString() ? `?${query.toString()}` : '';
  return apiFetch<SupplierReportDetailResponse>(
    `/api/v1/reports/suppliers/${encodeURIComponent(supplierId)}${suffix}`,
  );
}

/**
 * Ricerca globale su cinque sezioni.
 *
 * `types` restringe le sezioni richieste (i chip del pannello di ricerca): l'API risponde comunque
 * con tutte e cinque le sezioni, quelle non richieste vuote.
 */
export function searchGlobal(q: string, types?: SearchSectionKey[]): Promise<SearchResponse> {
  const query = new URLSearchParams({ q });
  if (types && types.length > 0) {
    query.set('types', types.join(','));
  }
  return apiFetch<SearchResponse>(`/api/v1/search?${query.toString()}`);
}

// --- Richieste di offerta ---

export interface RfqListParams {
  page: number;
  size: number;
  q?: string;
  status?: RfqStatus;
  sort: string;
}

export function listRfqs(params: RfqListParams): Promise<PageResponse<RfqResponse>> {
  const query = new URLSearchParams();
  query.set('page', String(params.page));
  query.set('size', String(params.size));
  query.set('sort', params.sort);
  if (params.q) {
    query.set('q', params.q);
  }
  if (params.status) {
    query.set('status', params.status);
  }
  return apiFetch<PageResponse<RfqResponse>>(`/api/v1/rfqs?${query.toString()}`);
}

export function getRfq(id: string): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(id)}`);
}

export function createRfq(request: CreateRfqRequest): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>('/api/v1/rfqs', { method: 'POST', body: request });
}

export function updateRfq(id: string, request: UpdateRfqRequest): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(id)}`, {
    method: 'PUT',
    body: request,
  });
}

export function replaceRfqLines(
  id: string,
  lines: CreateRfqRequest['lines'],
): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(id)}/lines`, {
    method: 'PUT',
    body: { lines },
  });
}

export function replaceRfqSuppliers(id: string, suppliers: string[]): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(id)}/suppliers`, {
    method: 'PUT',
    body: { suppliers },
  });
}

export function sendRfq(id: string): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(id)}/send`, {
    method: 'POST',
  });
}

export function closeRfq(id: string): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(id)}/close`, {
    method: 'POST',
  });
}

export function cancelRfq(id: string): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(id)}/cancel`, {
    method: 'POST',
  });
}

// --- Offerte ---

export function listRfqOffers(rfqId: string): Promise<OfferSummaryResponse[]> {
  return apiFetch<OfferSummaryResponse[]>(`/api/v1/rfqs/${encodeURIComponent(rfqId)}/offers`);
}

export function getOfferComparison(rfqId: string): Promise<OfferComparisonResponse> {
  return apiFetch<OfferComparisonResponse>(
    `/api/v1/rfqs/${encodeURIComponent(rfqId)}/offers/comparison`,
  );
}

export function createOffer(
  rfqId: string,
  request: CreateOfferRequest,
): Promise<OfferDetailResponse> {
  return apiFetch<OfferDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(rfqId)}/offers`, {
    method: 'POST',
    body: request,
  });
}

export function selectOffer(rfqId: string, offerId: string): Promise<RfqDetailResponse> {
  return apiFetch<RfqDetailResponse>(`/api/v1/rfqs/${encodeURIComponent(rfqId)}/selection`, {
    method: 'POST',
    body: { offerId },
  });
}

export function getOffer(id: string): Promise<OfferDetailResponse> {
  return apiFetch<OfferDetailResponse>(`/api/v1/offers/${encodeURIComponent(id)}`);
}

export function updateOffer(id: string, request: UpdateOfferRequest): Promise<OfferDetailResponse> {
  return apiFetch<OfferDetailResponse>(`/api/v1/offers/${encodeURIComponent(id)}`, {
    method: 'PUT',
    body: request,
  });
}

export function replaceOfferLines(
  id: string,
  lines: OfferLineRequest[],
): Promise<OfferDetailResponse> {
  return apiFetch<OfferDetailResponse>(`/api/v1/offers/${encodeURIComponent(id)}/lines`, {
    method: 'PUT',
    body: { lines },
  });
}

export function submitOffer(id: string): Promise<OfferDetailResponse> {
  return apiFetch<OfferDetailResponse>(`/api/v1/offers/${encodeURIComponent(id)}/submit`, {
    method: 'POST',
  });
}

export function withdrawOffer(id: string): Promise<OfferDetailResponse> {
  return apiFetch<OfferDetailResponse>(`/api/v1/offers/${encodeURIComponent(id)}/withdraw`, {
    method: 'POST',
  });
}

// --- Ordini ---

export interface OrderListParams {
  page: number;
  size: number;
  q?: string;
  status?: OrderStatus;
  sort: string;
}

export function listOrders(params: OrderListParams): Promise<PageResponse<OrderSummaryResponse>> {
  const query = new URLSearchParams();
  query.set('page', String(params.page));
  query.set('size', String(params.size));
  query.set('sort', params.sort);
  if (params.q) {
    query.set('q', params.q);
  }
  if (params.status) {
    query.set('status', params.status);
  }
  return apiFetch<PageResponse<OrderSummaryResponse>>(`/api/v1/orders?${query.toString()}`);
}

export function getOrder(id: string): Promise<OrderDetailResponse> {
  return apiFetch<OrderDetailResponse>(`/api/v1/orders/${encodeURIComponent(id)}`);
}

/** Nasce solo da un'offerta selezionata: il payload contiene solo l'offerta, i totali li calcola il server. */
export function createOrder(offerId: string): Promise<OrderDetailResponse> {
  return apiFetch<OrderDetailResponse>('/api/v1/orders', {
    method: 'POST',
    body: { offerId },
  });
}

export function submitOrder(id: string): Promise<OrderDetailResponse> {
  return apiFetch<OrderDetailResponse>(`/api/v1/orders/${encodeURIComponent(id)}/submit`, {
    method: 'POST',
  });
}

export function approveOrder(id: string): Promise<OrderDetailResponse> {
  return apiFetch<OrderDetailResponse>(`/api/v1/orders/${encodeURIComponent(id)}/approve`, {
    method: 'POST',
  });
}

export function rejectOrder(id: string, reason: string): Promise<OrderDetailResponse> {
  return apiFetch<OrderDetailResponse>(`/api/v1/orders/${encodeURIComponent(id)}/reject`, {
    method: 'POST',
    body: { reason },
  });
}

export function cancelOrder(id: string): Promise<OrderDetailResponse> {
  return apiFetch<OrderDetailResponse>(`/api/v1/orders/${encodeURIComponent(id)}/cancel`, {
    method: 'POST',
  });
}

// --- Consegne ---

export function listOrderDeliveries(orderId: string): Promise<DeliverySummaryResponse[]> {
  return apiFetch<DeliverySummaryResponse[]>(
    `/api/v1/orders/${encodeURIComponent(orderId)}/deliveries`,
  );
}

export function getDelivery(id: string): Promise<DeliveryDetailResponse> {
  return apiFetch<DeliveryDetailResponse>(`/api/v1/deliveries/${encodeURIComponent(id)}`);
}

/** Si registra dalla rotta dell'ordine: le righe citate devono essere le sue. */
export function createDelivery(
  orderId: string,
  request: CreateDeliveryRequest,
): Promise<DeliveryDetailResponse> {
  return apiFetch<DeliveryDetailResponse>(
    `/api/v1/orders/${encodeURIComponent(orderId)}/deliveries`,
    { method: 'POST', body: request },
  );
}

// --- Incidenti ---

export interface IncidentListParams {
  page: number;
  size: number;
  sort: string;
  orderId?: string;
  status?: IncidentStatus;
  type?: IncidentType;
}

export function listIncidents(
  params: IncidentListParams,
): Promise<PageResponse<IncidentSummaryResponse>> {
  const query = new URLSearchParams();
  query.set('page', String(params.page));
  query.set('size', String(params.size));
  query.set('sort', params.sort);
  if (params.orderId) {
    query.set('orderId', params.orderId);
  }
  if (params.status) {
    query.set('status', params.status);
  }
  if (params.type) {
    query.set('type', params.type);
  }
  return apiFetch<PageResponse<IncidentSummaryResponse>>(`/api/v1/incidents?${query.toString()}`);
}

export function listOrderIncidents(orderId: string): Promise<IncidentSummaryResponse[]> {
  return apiFetch<IncidentSummaryResponse[]>(
    `/api/v1/orders/${encodeURIComponent(orderId)}/incidents`,
  );
}

export function getIncident(id: string): Promise<IncidentDetailResponse> {
  return apiFetch<IncidentDetailResponse>(`/api/v1/incidents/${encodeURIComponent(id)}`);
}

/** Si apre dalla rotta dell'ordine: consegna e riga citate devono essere le sue. */
export function createIncident(
  orderId: string,
  request: CreateIncidentRequest,
): Promise<IncidentDetailResponse> {
  return apiFetch<IncidentDetailResponse>(
    `/api/v1/orders/${encodeURIComponent(orderId)}/incidents`,
    { method: 'POST', body: request },
  );
}

export function resolveIncident(id: string, note: string): Promise<IncidentDetailResponse> {
  return apiFetch<IncidentDetailResponse>(`/api/v1/incidents/${encodeURIComponent(id)}/resolve`, {
    method: 'POST',
    body: { note },
  });
}

export function rejectIncident(id: string, note: string): Promise<IncidentDetailResponse> {
  return apiFetch<IncidentDetailResponse>(`/api/v1/incidents/${encodeURIComponent(id)}/reject`, {
    method: 'POST',
    body: { note },
  });
}

// --- Utenti e password ---

export interface UserListParams {
  page: number;
  size: number;
  sort: string;
  q?: string;
}

export function listUsers(params: UserListParams): Promise<PageResponse<UserResponse>> {
  const query = new URLSearchParams();
  query.set('page', String(params.page));
  query.set('size', String(params.size));
  query.set('sort', params.sort);
  if (params.q) {
    query.set('q', params.q);
  }
  return apiFetch<PageResponse<UserResponse>>(`/api/v1/users?${query.toString()}`);
}

export function createUser(request: CreateUserRequest): Promise<UserResponse> {
  return apiFetch<UserResponse>('/api/v1/users', { method: 'POST', body: request });
}

export function updateUser(id: string, request: UpdateUserRequest): Promise<UserResponse> {
  return apiFetch<UserResponse>(`/api/v1/users/${encodeURIComponent(id)}`, {
    method: 'PATCH',
    body: request,
  });
}

/** Cambio della propria password: revoca tutte le sessioni, quindi si torna al login. */
export function changePassword(request: ChangePasswordRequest): Promise<void> {
  return apiFetch<void>('/api/v1/users/me/password', { method: 'PUT', body: request });
}

// --- Area personale: profilo, preferenze, sessioni ---

/** Modifica il proprio nome: email, ruoli e stato attivo non sono modificabili da qui. */
export function updateProfile(request: UpdateProfileRequest): Promise<UserResponse> {
  return apiFetch<UserResponse>('/api/v1/users/me', { method: 'PATCH', body: request });
}

export function getPreferences(): Promise<UserPreferencesResponse> {
  return apiFetch<UserPreferencesResponse>('/api/v1/users/me/preferences');
}

export function updatePreferences(
  request: UpdatePreferencesRequest,
): Promise<UserPreferencesResponse> {
  return apiFetch<UserPreferencesResponse>('/api/v1/users/me/preferences', {
    method: 'PATCH',
    body: request,
  });
}

/** Sessioni attive dell'utente autenticato, dalla più usata di recente. */
export function listSessions(): Promise<SessionResponse[]> {
  return apiFetch<SessionResponse[]>('/api/v1/users/me/sessions');
}

/** Revoca una sessione (la propria): `DELETE` senza corpo. */
export function revokeSession(sessionId: string): Promise<void> {
  return apiFetch<void>(`/api/v1/users/me/sessions/${encodeURIComponent(sessionId)}`, {
    method: 'DELETE',
  });
}

/** Revoca tutte le sessioni tranne quella corrente. */
export function revokeOtherSessions(): Promise<void> {
  return apiFetch<void>('/api/v1/users/me/sessions/others', { method: 'DELETE' });
}

// --- Scrittura delle anagrafiche ---

export function createSupplier(request: CreateSupplierRequest): Promise<SupplierResponse> {
  return apiFetch<SupplierResponse>('/api/v1/suppliers', { method: 'POST', body: request });
}

export function updateSupplier(
  id: string,
  request: UpdateSupplierRequest,
): Promise<SupplierResponse> {
  return apiFetch<SupplierResponse>(`/api/v1/suppliers/${encodeURIComponent(id)}`, {
    method: 'PATCH',
    body: request,
  });
}

export function createSupplierContact(
  supplierId: string,
  request: CreateSupplierContactRequest,
): Promise<SupplierContactResponse> {
  return apiFetch<SupplierContactResponse>(
    `/api/v1/suppliers/${encodeURIComponent(supplierId)}/contacts`,
    { method: 'POST', body: request },
  );
}

export function updateSupplierContact(
  supplierId: string,
  contactId: string,
  request: UpdateSupplierContactRequest,
): Promise<SupplierContactResponse> {
  return apiFetch<SupplierContactResponse>(
    `/api/v1/suppliers/${encodeURIComponent(supplierId)}/contacts/${encodeURIComponent(contactId)}`,
    { method: 'PATCH', body: request },
  );
}

export function deleteSupplierContact(supplierId: string, contactId: string): Promise<void> {
  return apiFetch<void>(
    `/api/v1/suppliers/${encodeURIComponent(supplierId)}/contacts/${encodeURIComponent(contactId)}`,
    { method: 'DELETE' },
  );
}

export function createProduct(request: CreateProductRequest): Promise<ProductResponse> {
  return apiFetch<ProductResponse>('/api/v1/products', { method: 'POST', body: request });
}

export function updateProduct(id: string, request: UpdateProductRequest): Promise<ProductResponse> {
  return apiFetch<ProductResponse>(`/api/v1/products/${encodeURIComponent(id)}`, {
    method: 'PATCH',
    body: request,
  });
}

// --- Ponte «Intake da PDF» (sezione locale) ---

/** Dice se il ponte verso n8n è configurato su questo server: un booleano, niente segreti. */
export function getIntakeBridgeStatus(): Promise<IntakeBridgeStatusResponse> {
  return apiFetch<IntakeBridgeStatusResponse>('/api/v1/intake/bridge');
}

/**
 * Invia il PDF al ponte del backend. Il corpo è un `FormData`: il `Content-Type` con il boundary
 * lo imposta il browser (vedi `apiFetch`), il file viaggia nella parte `file`.
 */
export function uploadIntakeDocument(
  file: File,
  signal?: AbortSignal,
): Promise<IntakeBridgeOfferResponse> {
  const body = new FormData();
  body.append('file', file, file.name);
  return apiFetch<IntakeBridgeOfferResponse>('/api/v1/intake/bridge/offers', {
    method: 'POST',
    body,
    signal,
  });
}

// --- Assistente in sola lettura ---

/** Dice se l'assistente è configurato su questo server: un booleano, niente segreti. */
export function getAssistantStatus(): Promise<AssistantStatusResponse> {
  return apiFetch<AssistantStatusResponse>('/api/v1/assistant/status');
}

/**
 * Domanda all'assistente. Il server legge con i permessi e l'ambito dell'utente e restituisce le
 * citazioni sui soli documenti letti: il client non manda né utente né ruoli.
 */
export function sendAssistantMessage(
  request: AssistantChatRequest,
): Promise<AssistantChatResponse> {
  return apiFetch<AssistantChatResponse>('/api/v1/assistant/chat', {
    method: 'POST',
    body: request,
  });
}
