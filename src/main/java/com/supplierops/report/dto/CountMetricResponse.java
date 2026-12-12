package com.supplierops.report.dto;

import java.math.BigDecimal;

/**
 * Indicatore espresso come rapporto fra due conteggi (ordini, giorni, incidenti).
 *
 * <p>Numeratore e denominatore sono sempre presenti, anche quando il valore è {@code null}: il
 * numero resta ricostruibile a mano. {@code value} è {@code null} quando il denominatore è zero,
 * perché "nessun dato" non è "prestazione nulla".</p>
 */
public record CountMetricResponse(BigDecimal value, long numerator, long denominator) {
}
