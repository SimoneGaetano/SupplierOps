package com.supplierops.offer.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.supplierops.catalog.domain.UnitOfMeasure;
import com.supplierops.offer.domain.OfferStatus;

/**
 * Confronto delle offerte di una richiesta: una matrice, nessuna classifica.
 *
 * <p>Le righe sono quelle della richiesta di offerta, con la <strong>quantità della richiesta</strong>:
 * è la stessa per tutte le offerte, quindi i prezzi sono confrontabili senza normalizzazioni. Per
 * ogni riga ci sono i valori dichiarati da ciascuna offerta che partecipa al confronto.</p>
 *
 * <p>Le offerte sono ordinate per nome del fornitore e i valori di ogni riga seguono lo stesso
 * ordine: due letture della stessa richiesta danno lo stesso documento. L'ordinamento non è per
 * prezzo e non esiste un campo "migliore": il confronto espone fatti, la scelta resta umana.</p>
 *
 * @param rfqId richiesta di offerta
 * @param rfqNumber numero leggibile della richiesta
 * @param currency valuta comune a tutte le offerte
 * @param lines righe della richiesta con i valori dichiarati
 * @param offers totali e stato di ciascuna offerta, nello stesso ordine dei valori
 */
public record OfferComparisonResponse(UUID rfqId, String rfqNumber, String currency,
                                      List<ComparisonLine> lines, List<ComparisonOffer> offers) {

    /**
     * Riga della richiesta con le quotazioni ricevute.
     *
     * @param quantity quantità richiesta, presa dalla riga della richiesta di offerta
     * @param quotes valori dichiarati dalle offerte, nell'ordine di {@code offers}
     */
    public record ComparisonLine(UUID rfqLineId, UUID productId, String sku, String productName,
                                 UnitOfMeasure unitOfMeasure, BigDecimal quantity,
                                 List<ComparisonQuote> quotes) {
    }

    /**
     * Quotazione di una riga da parte di un'offerta.
     *
     * @param offerId offerta che ha dichiarato questi valori
     * @param lineTotal prezzo per quantità, arrotondato a due decimali
     */
    public record ComparisonQuote(UUID offerId, BigDecimal unitPrice, BigDecimal lineTotal,
                                  Integer leadTimeDays, String note) {
    }

    /**
     * Offerta che partecipa al confronto, con il proprio totale.
     *
     * @param total somma delle righe arrotondate, ricalcolata in lettura
     * @param expired validità dichiarata già passata
     */
    public record ComparisonOffer(UUID offerId, UUID supplierId, String supplierName,
                                  OfferStatus status, BigDecimal total, String currency,
                                  LocalDate validUntil, boolean expired) {
    }
}
