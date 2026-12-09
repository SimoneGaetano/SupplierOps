package com.supplierops.offer.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Riga d'offerta in scrittura: quale riga della richiesta si quota, a che prezzo e in che tempi.
 *
 * <p>La quantità <strong>non</strong> è nel payload: viene dalla riga della richiesta di offerta,
 * così tutte le offerte della stessa richiesta sono confrontabili per costruzione. Anche un totale
 * inviato dal client non avrebbe dove finire: non è una colonna, si calcola.</p>
 *
 * @param rfqLineId riga della richiesta di offerta, deve appartenere alla stessa richiesta
 * @param unitPrice prezzo unitario, maggiore di zero, al massimo quattro decimali
 * @param leadTimeDays giorni di consegna dichiarati, interi e non negativi
 * @param note annotazione facoltativa sulla riga
 */
public record OfferLineRequest(
        @NotNull(message = "La riga della richiesta di offerta è obbligatoria")
        UUID rfqLineId,

        @NotNull(message = "Il prezzo unitario è obbligatorio")
        @Positive(message = "Il prezzo unitario deve essere maggiore di zero")
        @Digits(integer = 15, fraction = 4, message = "Il prezzo unitario ammette al massimo 4 decimali")
        BigDecimal unitPrice,

        @NotNull(message = "I giorni di consegna sono obbligatori")
        @PositiveOrZero(message = "I giorni di consegna non possono essere negativi")
        Integer leadTimeDays,

        @Size(max = 500, message = "La nota non può superare 500 caratteri")
        String note) {
}
