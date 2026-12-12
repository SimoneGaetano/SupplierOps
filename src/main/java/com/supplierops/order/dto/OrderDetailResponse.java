package com.supplierops.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.supplierops.order.domain.FulfillmentStatus;
import com.supplierops.order.domain.OrderStatus;

/**
 * Dettaglio di un ordine, con le righe e i dati dell'approvazione.
 *
 * <p>I totali sono quelli memorizzati: l'ordine è un impegno e le due letture (creazione e dettaglio)
 * devono dare lo stesso numero. Il numero leggibile della richiesta di offerta è incluso perché è il
 * riferimento con cui si parla del documento a voce. {@code approvedBy}, {@code approvedAt},
 * {@code rejectionReason} e {@code cancelledAt} sono valorizzati solo dalla transizione che li
 * produce.</p>
 */
public record OrderDetailResponse(UUID id, String number, UUID offerId, UUID rfqId, String rfqNumber,
                                  UUID supplierId, String supplierName, OrderStatus status,
                                  FulfillmentStatus fulfillmentStatus, String currency,
                                  BigDecimal subtotal, BigDecimal totalAmount, UUID approvedBy,
                                  Instant approvedAt, String rejectionReason, Instant cancelledAt,
                                  Instant createdAt, Instant updatedAt,
                                  List<OrderLineResponse> lines) {
}
