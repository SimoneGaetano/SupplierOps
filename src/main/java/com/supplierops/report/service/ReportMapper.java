package com.supplierops.report.service;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.supplierops.incident.domain.IncidentType;
import com.supplierops.report.domain.KpiRatios;
import com.supplierops.report.dto.CountMetricResponse;
import com.supplierops.report.dto.QuantityMetricResponse;
import com.supplierops.report.dto.ReportCountsResponse;
import com.supplierops.report.dto.SupplierMetricsResponse;
import com.supplierops.report.dto.SupplierReportResponse;
import com.supplierops.report.repository.SupplierMetricsProjection;

/**
 * Conversione riga aggregata → DTO dei KPI.
 *
 * <p>I valori non si ricalcolano qui a partire da altri valori: la query ha già prodotto numeratori
 * e denominatori, e il mapper applica solo la regola comune del rapporto ({@link KpiRatios}). Le
 * righe assenti — fornitore esistente senza ordini nella finestra — diventano metriche {@code null}
 * e conteggi a zero, che è la stessa cosa che dire "non ci sono dati".</p>
 */
@Component
public class ReportMapper {

    public SupplierReportResponse toSummary(SupplierMetricsProjection row) {
        return new SupplierReportResponse(row.getSupplierId(), row.getSupplierName(), toMetrics(row));
    }

    public SupplierMetricsResponse toMetrics(SupplierMetricsProjection row) {
        if (row == null) {
            return new SupplierMetricsResponse(
                    new CountMetricResponse(null, 0, 0),
                    new QuantityMetricResponse(null, zero(), zero()),
                    new CountMetricResponse(null, 0, 0),
                    new CountMetricResponse(null, 0, 0));
        }
        return new SupplierMetricsResponse(
                new CountMetricResponse(
                        KpiRatios.of(row.getOnTimeOrders(), row.getCompletedOrders()),
                        row.getOnTimeOrders(), row.getCompletedOrders()),
                new QuantityMetricResponse(
                        KpiRatios.of(row.getQuantityReceived(), row.getQuantityOrdered()),
                        row.getQuantityReceived(), row.getQuantityOrdered()),
                new CountMetricResponse(
                        KpiRatios.of(row.getLeadTimeDaysSum(), row.getDeliveredOrders()),
                        row.getLeadTimeDaysSum(), row.getDeliveredOrders()),
                new CountMetricResponse(
                        KpiRatios.of(row.getIncidentCount(), row.getApprovedOrders()),
                        row.getIncidentCount(), row.getApprovedOrders()));
    }

    public ReportCountsResponse toCounts(SupplierMetricsProjection row,
                                          Map<IncidentType, Long> incidentsByType) {
        if (row == null) {
            return new ReportCountsResponse(0, 0, 0, 0, incidentsByType, 0);
        }
        return new ReportCountsResponse(row.getApprovedOrders(), row.getCompletedOrders(),
                row.getDeliveredOrders(), row.getDeliveredOrderLines(), incidentsByType,
                row.getOpenIncidentCount());
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(KpiRatios.SCALE);
    }
}
