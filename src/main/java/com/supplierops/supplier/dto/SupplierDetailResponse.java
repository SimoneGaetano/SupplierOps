package com.supplierops.supplier.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Dettaglio del fornitore, con i contatti annidati.
 *
 * <p>È la risposta di {@code GET /api/v1/suppliers/{id}}: i contatti sono ordinati per nome, quindi
 * il JSON è stabile e confrontabile nei test.</p>
 */
public record SupplierDetailResponse(UUID id, String name, String vatNumber, String email, String phone,
                                     String addressLine, String city, String postalCode,
                                     String countryCode, boolean active, Instant createdAt,
                                     Instant updatedAt, List<SupplierContactResponse> contacts) {
}
