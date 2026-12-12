package com.supplierops.report.dto;

import java.util.Map;

import com.supplierops.incident.domain.IncidentType;

/**
 * Conteggi che compongono le metriche di un fornitore, esposti nel dettaglio.
 *
 * <p>Servono a rifare i calcoli senza indovinare: gli ordini approvati sono il denominatore del
 * tasso di incidenti, i completati quello dell'on-time, quelli con consegna il denominatore di fill
 * rate e lead time, e le righe sono quelle sommate dal fill rate. Gli incidenti per tipo e quelli
 * aperti spiegano il numeratore del tasso di incidenti. La mappa contiene sempre tutti i tipi, con
 * zero dove non ce ne sono: una chiave che compare e una che sparisce rendono fragile il client.</p>
 */
public record ReportCountsResponse(long approvedOrders, long completedOrders,
                                   long deliveredOrders, long deliveredOrderLines,
                                   Map<IncidentType, Long> incidentsByType, long openIncidents) {
}
