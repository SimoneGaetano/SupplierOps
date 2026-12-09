package com.supplierops.rfq.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/**
 * Sostituzione completa dei fornitori invitati a una richiesta di offerta in bozza.
 *
 * <p>La lista vuota è ammessa (nessun destinatario), ma l'invio richiede almeno un fornitore
 * attivo. I fornitori indicati devono esistere: un identificativo sconosciuto è un 404 e nulla
 * viene modificato.</p>
 */
public record ReplaceRfqSuppliersRequest(
        @NotNull(message = "L'elenco dei fornitori è obbligatorio")
        List<UUID> suppliers) {
}
