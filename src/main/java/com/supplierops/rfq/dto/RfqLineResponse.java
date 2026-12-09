package com.supplierops.rfq.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.supplierops.catalog.domain.UnitOfMeasure;

/**
 * Riga di una richiesta di offerta in lettura.
 *
 * <p>Prodotto, unità di misura e quantità sono i dati che un fornitore deve quotare; {@code sku} e
 * {@code productName} evitano al client una seconda chiamata al catalogo.</p>
 */
public record RfqLineResponse(UUID id, UUID productId, String sku, String productName,
                              UnitOfMeasure unitOfMeasure, BigDecimal quantity, String note) {
}
