import { apiFetch } from './client';
import type {
  CreateOfferRequest,
  CreateRfqRequest,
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
  SupplierDetailResponse,
  SupplierReportDetailResponse,
  SupplierReportResponse,
  SupplierResponse,
  UpdateOfferRequest,
  UpdateRfqRequest,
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
