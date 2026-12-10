package com.supplierops.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * Calcolo degli importi di un documento commerciale: un solo posto, una sola sequenza di
 * arrotondamento.
 *
 * <p>Il prezzo unitario ha quattro decimali e la quantità ne ha quattro: il loro prodotto non è un
 * importo. Si arrotonda quindi il totale di ogni riga a due decimali con {@code HALF_UP} e si
 * sommano le righe <strong>già arrotondate</strong>. Sommare prima e arrotondare dopo darebbe un
 * totale diverso di qualche centesimo, e il difetto sarebbe visibile confrontando il dettaglio con
 * la lista.</p>
 *
 * <p>Vive in {@code common} perché lo usano sia le offerte (dove i totali sono derivati a ogni
 * lettura) sia gli ordini (dove i totali sono memorizzati e riverificati prima dell'approvazione).
 * Due formule parallele, prima o poi, divergono: un ordine nato da un'offerta mostrerebbe un totale
 * diverso da quello dell'offerta senza che nessuno abbia sbagliato nulla.</p>
 */
public final class MoneyAmounts {

    /** Scala degli importi: due decimali, come il totale di un documento. */
    public static final int AMOUNT_SCALE = 2;

    private MoneyAmounts() {
    }

    /**
     * Totale di riga: prezzo unitario per quantità, arrotondato a due decimali.
     *
     * @param unitPrice prezzo unitario (scala 4), maggiore di zero
     * @param quantity quantità della riga (scala 4), maggiore di zero
     * @return importo della riga
     */
    public static BigDecimal lineTotal(BigDecimal unitPrice, BigDecimal quantity) {
        return unitPrice.multiply(quantity).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Totale del documento: somma delle righe già arrotondate.
     *
     * @param lineTotals totali di riga
     * @return totale del documento, {@code 0.00} quando non ci sono righe
     */
    public static BigDecimal documentTotal(Collection<BigDecimal> lineTotals) {
        return lineTotals.stream()
                .reduce(BigDecimal.ZERO.setScale(AMOUNT_SCALE), BigDecimal::add);
    }
}
