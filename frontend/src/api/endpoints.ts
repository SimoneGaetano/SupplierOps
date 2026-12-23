import { apiFetch } from './client';
import type {
  PageResponse,
  ProductResponse,
  SearchResponse,
  SearchSectionKey,
  SupplierDetailResponse,
  SupplierReportDetailResponse,
  SupplierReportResponse,
  SupplierResponse,
  UserResponse,
} from './types';

/** Funzioni di chiamata agli endpoint di sola lettura usati in questa milestone. */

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
