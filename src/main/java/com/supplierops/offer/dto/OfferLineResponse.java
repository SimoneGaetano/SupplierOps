package com.supplierops.offer.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.supplierops.catalog.domain.UnitOfMeasure;

/**
 * Riga d'offerta in lettura, con la quantità della richiesta e il totale calcolato.
 *
 * <p>La quantità arriva dalla riga della richiesta di offerta: è la stessa per tutte le offerte,
 * quindi il client non deve incrociare due risposte per capire su quale base è stato calcolato il
 * totale. {@code lineTotal} è prezzo per quantità, arrotondato a due decimali.</p>
 */
public record OfferLineResponse(UUID id, UUID rfqLineId, UUID productId, String sku,
                                String productName, UnitOfMeasure unitOfMeasure,
                                BigDecimal quantity, BigDecimal unitPrice, BigDecimal lineTotal,
                                Integer leadTimeDays, String note) {
}
