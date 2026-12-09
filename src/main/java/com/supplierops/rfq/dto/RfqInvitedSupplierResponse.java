package com.supplierops.rfq.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Fornitore invitato a una richiesta di offerta, in lettura.
 *
 * <p>Lo stato del fornitore è il suo {@code active}: un invitato disattivato dopo la creazione
 * della bozza resta nell'elenco ma impedisce l'invio.</p>
 */
public record RfqInvitedSupplierResponse(UUID supplierId, String supplierName, boolean active,
                                         Instant invitedAt) {
}
