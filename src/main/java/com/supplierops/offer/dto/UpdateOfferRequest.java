package com.supplierops.offer.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Size;

/**
 * Sostituzione di nota e validità di un'offerta in bozza.
 *
 * <p>È il completamento della registrazione parziale: il buyer inserisce i prezzi, poi riporta la
 * validità dichiarata dal fornitore. Fuori dalla bozza la modifica è rifiutata, perché l'offerta è
 * già una dichiarazione.</p>
 *
 * @param validUntil ultimo giorno di validità; {@code null} la rimuove
 * @param note nota facoltativa; {@code null} la rimuove
 */
public record UpdateOfferRequest(
        LocalDate validUntil,

        @Size(max = 1000, message = "La nota non può superare 1000 caratteri")
        String note) {
}
