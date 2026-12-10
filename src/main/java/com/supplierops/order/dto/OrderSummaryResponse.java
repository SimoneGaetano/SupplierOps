package com.supplierops.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.supplierops.order.domain.FulfillmentStatus;
import com.supplierops.order.domain.OrderStatus;

/**
 * Ordine in forma leggera: numero, fornitore, stato, totale e data di creazione.
 *
 * <p>È la rappresentazione dell'elenco. Le righe non ci sono: una pagina di ordini con le righe
 * annidate richiederebbe una query per documento. {@code fulfillmentStatus} compare anche qui perché
 * chi guarda una lista di ordini vuole sapere subito se qualcosa è già arrivato.</p>
 */
public record OrderSummaryResponse(UUID id, String number, UUID supplierId, String supplierName,
                                   OrderStatus status, FulfillmentStatus fulfillmentStatus,
                                   String currency, BigDecimal totalAmount, Instant createdAt) {
}
