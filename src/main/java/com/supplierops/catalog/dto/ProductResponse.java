package com.supplierops.catalog.dto;

import java.time.Instant;
import java.util.UUID;

import com.supplierops.catalog.domain.UnitOfMeasure;

/** Rappresentazione pubblica di un articolo di catalogo. */
public record ProductResponse(UUID id, String sku, String name, String description,
                              UnitOfMeasure unitOfMeasure, boolean active,
                              Instant createdAt, Instant updatedAt) {
}
