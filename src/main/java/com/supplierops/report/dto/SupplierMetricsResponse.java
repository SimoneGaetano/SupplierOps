package com.supplierops.report.dto;

/**
 * Le quattro metriche di un fornitore, nella forma con cui vengono esposte.
 *
 * <p>Sono raggruppate in un oggetto unico perché la lista e il dettaglio devono dire gli stessi
 * numeri: il dettaglio aggiunge i conteggi, non una seconda versione delle metriche.</p>
 */
public record SupplierMetricsResponse(CountMetricResponse onTimeDeliveryRate,
                                      QuantityMetricResponse fillRate,
                                      CountMetricResponse averageLeadTimeDays,
                                      CountMetricResponse incidentRate) {
}
