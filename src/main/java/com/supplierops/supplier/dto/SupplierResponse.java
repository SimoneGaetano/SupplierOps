package com.supplierops.supplier.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Rappresentazione del fornitore nelle liste e nelle risposte di creazione e modifica.
 *
 * <p>Non contiene i contatti: una pagina di fornitori con tutti i contatti annidati
 * costringerebbe una query per fornitore (o un join che duplica le righe) e caricherebbe dati che
 * la lista non mostra. I contatti ci sono solo nel dettaglio, {@link SupplierDetailResponse}.</p>
 */
public record SupplierResponse(UUID id, String name, String vatNumber, String email, String phone,
                               String addressLine, String city, String postalCode, String countryCode,
                               boolean active, Instant createdAt, Instant updatedAt) {
}
