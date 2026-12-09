package com.supplierops.rfq.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Riga di una richiesta di offerta in scrittura: prodotto, quantità e nota facoltativa.
 *
 * <p>Il prodotto è indicato per identificativo: descrizione e unità di misura non si copiano, si
 * leggono dal catalogo. La quantità è positiva per regola di dominio, quindi anche il vincolo
 * {@code ck_rfq_line_quantity} del database la richiede maggiore di zero.</p>
 *
 * @param productId articolo richiesto, deve esistere in catalogo
 * @param quantity quantità richiesta, maggiore di zero, al massimo quattro decimali
 * @param note annotazione facoltativa sulla riga
 */
public record RfqLineRequest(
        @NotNull(message = "Il prodotto è obbligatorio")
        UUID productId,

        @NotNull(message = "La quantità è obbligatoria")
        @Positive(message = "La quantità deve essere maggiore di zero")
        @Digits(integer = 14, fraction = 4, message = "La quantità ammette al massimo 4 decimali")
        BigDecimal quantity,

        @Size(max = 500, message = "La nota non può superare 500 caratteri")
        String note) {
}
