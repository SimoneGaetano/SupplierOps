package com.supplierops.report.dto;

import java.math.BigDecimal;

/**
 * Indicatore espresso come rapporto fra due quantità (il fill rate: ricevuto su ordinato).
 *
 * <p>I campi si chiamano numeratore e denominatore come negli altri indicatori, ma qui sono
 * quantità e non conteggi: la somma dei pezzi ricevuti divisa per la somma dei pezzi ordinati, sugli
 * ordini che hanno almeno una consegna. Il valore è {@code null} quando il denominatore è zero.</p>
 */
public record QuantityMetricResponse(BigDecimal value, BigDecimal numerator, BigDecimal denominator) {
}
