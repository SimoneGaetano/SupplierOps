package com.supplierops.delivery.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Dettaglio di una consegna, con le righe e il riferimento all'ordine.
 *
 * <p>Il numero dell'ordine è incluso perché è il modo in cui si parla del documento a voce
 * ("la consegna del PO-2026-000042"): un UUID non serve a nessuno in una telefonata. Le righe
 * portano prodotto, quantità e nota della singola riga.</p>
 */
public record DeliveryDetailResponse(UUID id, UUID orderId, String orderNumber, Instant deliveredAt,
                                     UUID receivedBy, String note, Instant createdAt,
                                     List<DeliveryLineResponse> lines) {
}
