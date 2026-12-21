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
