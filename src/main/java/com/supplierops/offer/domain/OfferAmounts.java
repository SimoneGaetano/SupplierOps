package com.supplierops.offer.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * Calcolo degli importi di un'offerta: un solo posto, una sola sequenza di arrotondamento.
 *
 * <p>Il prezzo unitario ha quattro decimali e la quantità della riga di richiesta ne ha quattro:
 * il loro prodotto non è un importo. Si arrotonda quindi il totale di ogni riga a due decimali con
 * {@code HALF_UP} e si sommano le righe <strong>già arrotondate</strong>. Sommare prima e
 * arrotondare dopo darebbe un totale diverso di qualche centesimo, e il difetto sarebbe visibile
 * confrontando il dettaglio con la lista.</p>
 *
 * <p>Nessun totale è memorizzato: ogni lettura lo ricalcola da prezzo e quantità. È il motivo per
 * cui le tre rappresentazioni (dettaglio, lista, confronto) chiamano tutte questi metodi.</p>
 */
public final class OfferAmounts {

    /** Scala degli importi: due decimali, come il totale di un documento. */
    public static final int AMOUNT_SCALE = 2;

    private OfferAmounts() {
    }

    /**
     * Totale di riga: prezzo unitario per quantità, arrotondato a due decimali.
     *
     * @param unitPrice prezzo unitario (scala 4), maggiore di zero
     * @param quantity quantità della riga della richiesta di offerta
     * @return importo della riga
     */
    public static BigDecimal lineTotal(BigDecimal unitPrice, BigDecimal quantity) {
        return unitPrice.multiply(quantity).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Totale dell'offerta: somma delle righe già arrotondate.
     *
     * @param lineTotals totali di riga
     * @return totale del documento, {@code 0.00} quando non ci sono righe
     */
    public static BigDecimal documentTotal(Collection<BigDecimal> lineTotals) {
        return lineTotals.stream()
                .reduce(BigDecimal.ZERO.setScale(AMOUNT_SCALE), BigDecimal::add);
    }
}
