package com.supplierops.report.dto;

import java.util.UUID;

/**
 * Una voce dell'elenco dei KPI: fornitore e le sue quattro metriche.
 *
 * <p>Le voci sono ordinate per nome del fornitore e non esiste un punteggio complessivo: il report
 * descrive, non classifica.</p>
 */
public record SupplierReportResponse(UUID supplierId, String supplierName,
                                     SupplierMetricsResponse metrics) {
}
