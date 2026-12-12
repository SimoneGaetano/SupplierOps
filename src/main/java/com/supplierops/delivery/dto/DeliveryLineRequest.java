package com.supplierops.delivery.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Riga di una consegna in scrittura.
 *
 * <p>La riga nomina la <strong>riga d'ordine</strong> consegnata, non il prodotto: due righe
 * d'ordine dello stesso prodotto non esistono (verrebbe dalla stessa riga della richiesta di
 * offerta), ma il prodotto non basta a identificare ciò che è stato ordinato. La quantità è quella
 * di <em>questa</em> consegna, non la cumulata: il totale lo conosce il server.</p>
 *
 * @param purchaseOrderLineId riga dell'ordine, deve appartenere all'ordine indicato nel percorso
 * @param quantity quantità arrivata con questa consegna, maggiore di zero
 * @param note annotazione facoltativa sulla riga
 */
public record DeliveryLineRequest(
        @NotNull(message = "La riga dell'ordine è obbligatoria")
        UUID purchaseOrderLineId,

        @NotNull(message = "La quantità consegnata è obbligatoria")
        @Positive(message = "La quantità consegnata deve essere maggiore di zero")
        @Digits(integer = 14, fraction = 4, message = "La quantità ammette al massimo 4 decimali")
        BigDecimal quantity,

        @Size(max = 500, message = "La nota non può superare 500 caratteri")
        String note) {
}
