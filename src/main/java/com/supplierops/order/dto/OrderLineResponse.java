package com.supplierops.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.supplierops.catalog.domain.UnitOfMeasure;

/**
 * Riga d'ordine con lo snapshot dei valori commerciali.
 *
 * <p>Descrizione, unità, prezzo e giorni di consegna sono quelli copiati alla creazione: non
 * cambiano se cambiano prodotto o offerta. {@code quantityReceived} nasce a zero e cresce con le
 * consegne.</p>
 */
public record OrderLineResponse(UUID id, UUID offerLineId, UUID productId, String sku,
                                String description, UnitOfMeasure unitOfMeasure,
                                BigDecimal unitPrice, Integer leadTimeDays,
                                BigDecimal quantityOrdered, BigDecimal lineTotal,
                                BigDecimal quantityReceived) {
}
