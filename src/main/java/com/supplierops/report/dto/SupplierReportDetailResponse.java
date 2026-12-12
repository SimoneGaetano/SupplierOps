package com.supplierops.report.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Dettaglio dei KPI di un fornitore: le quattro metriche più i conteggi che le compongono.
 *
 * <p>La finestra è riportata nella risposta perché il numero ha senso solo insieme all'intervallo
 * su cui è stato calcolato; se il client non ha passato le date, qui vede quelle applicate. Un
 * fornitore esistente senza ordini approvati nella finestra risponde comunque, con metriche
 * {@code null} e conteggi a zero: non è un errore, è l'assenza di dati.</p>
 */
public record SupplierReportDetailResponse(UUID supplierId, String supplierName,
                                           LocalDate from, LocalDate to,
                                           SupplierMetricsResponse metrics,
                                           ReportCountsResponse counts) {
}
