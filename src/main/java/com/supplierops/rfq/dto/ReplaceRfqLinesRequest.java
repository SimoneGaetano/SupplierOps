package com.supplierops.rfq.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Sostituzione completa delle righe di una richiesta di offerta in bozza.
 *
 * <p>Niente endpoint di aggiunta e rimozione: una sola rotta con semantica unica, "queste sono le
 * righe". La lista vuota è ammessa — una bozza si compone a pezzi e le righe possono essere
 * ricostruite — ma l'invio richiede che ce ne sia almeno una.</p>
 */
public record ReplaceRfqLinesRequest(
        @NotNull(message = "L'elenco delle righe è obbligatorio")
        @Valid
        List<RfqLineRequest> lines) {
}
