package com.supplierops.offer.dto;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Registrazione di un'offerta in bozza, per conto di un fornitore invitato.
 *
 * <p>Non esiste un portale fornitori: l'offerta la registra chi gestisce il procurement, indicando
 * il fornitore che ha risposto. Lo stato non è nel payload — lo decide il server — e non ci sono
 * totali: gli importi si calcolano dal prezzo e dalla quantità della richiesta.</p>
 *
 * <p>La validità può mancare in bozza: è obbligatoria alla presentazione, quando il fornitore
 * dichiara davvero fino a quando mantiene il prezzo.</p>
 *
 * @param supplierId fornitore invitato che ha risposto
 * @param currency valuta dichiarata, facoltativa: se presente deve essere quella configurata
 * @param validUntil ultimo giorno di validità dell'offerta
 * @param note nota facoltativa
 */
public record CreateOfferRequest(
        @NotNull(message = "Il fornitore è obbligatorio")
        UUID supplierId,

        @Pattern(regexp = "^[A-Za-z]{3}$", message = "La valuta deve essere un codice ISO 4217 di tre lettere")
        String currency,

        LocalDate validUntil,

        @Size(max = 1000, message = "La nota non può superare 1000 caratteri")
        String note) {
}
