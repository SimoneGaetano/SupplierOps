package com.supplierops.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.supplierops.catalog.domain.UnitOfMeasure;

/**
 * Riga d'ordine con lo snapshot dei valori commerciali.
 *
 * <p>Descrizione, unità e prezzo sono quelli copiati alla creazione: non cambiano se cambiano
 * prodotto o offerta. {@code quantityReceived} nasce a zero e resta tale finché non arriveranno le
 * consegne.</p>
 */
public record OrderLineResponse(UUID id, UUID offerLineId, UUID productId, String sku,
                                String description, UnitOfMeasure unitOfMeasure,
                                BigDecimal unitPrice, BigDecimal quantityOrdered,
                                BigDecimal lineTotal, BigDecimal quantityReceived) {
}
