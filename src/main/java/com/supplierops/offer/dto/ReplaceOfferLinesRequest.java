package com.supplierops.offer.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Sostituzione completa delle righe di un'offerta in bozza.
 *
 * <p>Niente endpoint di aggiunta e rimozione: una sola rotta con semantica unica, "queste sono le
 * righe". La lista vuota è ammessa — la registrazione di un'offerta si fa a pezzi — ma la
 * presentazione richiede che ci sia una riga per ogni riga della richiesta di offerta.</p>
 *
 * <p>{@code @Valid} sta sul <strong>tipo degli elementi</strong>: la validazione deve scendere
 * dentro ogni riga, non fermarsi alla lista.</p>
 */
public record ReplaceOfferLinesRequest(
        @NotNull(message = "L'elenco delle righe è obbligatorio")
        List<@Valid OfferLineRequest> lines) {
}
