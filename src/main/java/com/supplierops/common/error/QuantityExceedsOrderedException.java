package com.supplierops.common.error;

import java.math.BigDecimal;

import org.springframework.http.HttpStatus;

/**
 * La consegna porterebbe la quantità ricevuta oltre quella ordinata.
 *
 * <p>La quantità ordinata è un impegno: in v1 non esiste tolleranza, quindi l'eccedenza è rifiutata
 * e la transazione non scrive nulla. Il messaggio riporta le quantità (ordinate, già ricevute,
 * richieste) perché l'errore più probabile è una digitazione, e chi corregge deve vedere subito di
 * quanto sta sforando.</p>
 */
public class QuantityExceedsOrderedException extends ApiException {

    public QuantityExceedsOrderedException(String description, BigDecimal quantityOrdered,
                                           BigDecimal quantityReceived, BigDecimal quantityDelivered) {
        super(HttpStatus.CONFLICT, ApiErrorCode.QUANTITY_EXCEEDS_ORDERED,
                "La riga \"" + description + "\" ha " + quantityOrdered.stripTrailingZeros().toPlainString()
                        + " ordinati e " + quantityReceived.stripTrailingZeros().toPlainString()
                        + " già ricevuti: consegnarne "
                        + quantityDelivered.stripTrailingZeros().toPlainString()
                        + " supererebbe la quantità ordinata");
    }
}
