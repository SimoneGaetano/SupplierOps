package com.supplierops.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/**
 * Creazione di un ordine da un'offerta selezionata.
 *
 * <p>Il payload contiene solo l'offerta: numero, fornitore, valuta, righe e totali li ricava il
 * server dall'offerta e dalle righe della richiesta. {@code subtotal} e {@code totalAmount} sono
 * accettati per non far fallire un client che li invia, ma vengono <strong>ignorati</strong>: un
 * importo che arriva dall'esterno non è mai un importo verificato.</p>
 *
 * @param offerId offerta selezionata da ordinare
 * @param subtotal importo inviato dal client: ignorato, il server lo ricalcola
 * @param totalAmount importo inviato dal client: ignorato, il server lo ricalcola
 */
public record CreateOrderRequest(
        @NotNull(message = "L'offerta da ordinare è obbligatoria")
        UUID offerId,

        BigDecimal subtotal,

        BigDecimal totalAmount) {
}
