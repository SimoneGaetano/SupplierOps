package com.supplierops.rfq.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Sostituzione dell'intestazione di una richiesta di offerta in bozza.
 *
 * <p>{@code PUT} ha semantica di sostituzione: il payload descrive per intero titolo, descrizione e
 * scadenza. Per la descrizione facoltativa l'assenza del campo significa "nessuna descrizione".
 * Fuori dalla bozza la modifica è rifiutata: dopo l'invio il documento è congelato.</p>
 */
public record UpdateRfqRequest(
        @NotBlank(message = "Il titolo è obbligatorio")
        @Size(max = 200, message = "Il titolo non può superare 200 caratteri")
        String title,

        @Size(max = 2000, message = "La descrizione non può superare 2000 caratteri")
        String description,

        LocalDate dueDate) {
}
