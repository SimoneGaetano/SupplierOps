package com.supplierops.report.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Arrotondamenti degli indicatori: un solo punto in cui si decide come nasce un valore.
 *
 * <p>Tutti i rapporti hanno quattro decimali e arrotondamento {@code HALF_UP}, così lo stesso
 * insieme di dati produce sempre lo stesso numero e il confronto a mano con la risposta è
 * possibile. La regola che conta davvero è quella del denominatore: se è <strong>zero</strong> il
 * valore è {@code null}, mai {@code 0}. "Nessun ordine completato" e "tutti gli ordini consegnati
 * in ritardo" non sono la stessa cosa, e un KPI non deve confonderli.</p>
 */
public final class KpiRatios {

    /** Decimali esposti per ogni rapporto. */
    public static final int SCALE = 4;

    private KpiRatios() {
    }

    /**
     * Rapporto fra due conteggi.
     *
     * @param numerator numeratore, ad esempio gli ordini consegnati in tempo
     * @param denominator denominatore, ad esempio gli ordini completati
     * @return il rapporto a quattro decimali, oppure {@code null} se il denominatore è zero
     */
    public static BigDecimal of(long numerator, long denominator) {
        if (denominator == 0) {
            return null;
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Rapporto fra due quantità (è il caso del fill rate: pezzi ricevuti su pezzi ordinati).
     *
     * @param numerator quantità al numeratore
     * @param denominator quantità al denominatore
     * @return il rapporto a quattro decimali, oppure {@code null} se il denominatore è zero o assente
     */
    public static BigDecimal of(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.signum() == 0) {
            return null;
        }
        return numerator.divide(denominator, SCALE, RoundingMode.HALF_UP);
    }
}
