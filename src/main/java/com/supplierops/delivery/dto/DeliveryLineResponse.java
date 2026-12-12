package com.supplierops.delivery.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.supplierops.catalog.domain.UnitOfMeasure;

/**
 * Riga di consegna in lettura.
 *
 * <p>La descrizione e l'unità di misura sono quelle dello snapshot d'ordine, non del catalogo: la
 * consegna riguarda ciò che è stato ordinato, e rinominare il prodotto domani non deve cambiare la
 * storia. {@code quantityDelivered} è la quantità di questa consegna; quanto è arrivato in totale si
 * legge sulle righe dell'ordine, dove la quantità ricevuta è cumulativa.</p>
 */
public record DeliveryLineResponse(UUID id, UUID purchaseOrderLineId, UUID productId, String sku,
                                   String description, UnitOfMeasure unitOfMeasure,
                                   BigDecimal quantityDelivered, String note) {
}
