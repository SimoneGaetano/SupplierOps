package com.supplierops.supplier.dto;

import java.time.Instant;
import java.util.UUID;

/** Contatto del fornitore come appare nel dettaglio e nelle risposte di creazione e modifica. */
public record SupplierContactResponse(UUID id, String fullName, String email, String phone,
                                      String jobTitle, boolean primaryContact, Instant createdAt) {
}
