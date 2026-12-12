package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * L'ordine ha almeno una consegna registrata e non può essere annullato.
 *
 * <p>Annullare significa che l'impegno non esiste più: se la merce è già arrivata, il fatto
 * contraddice lo stato. Una merce arrivata su un ordine che non serve più si documenta con una
 * contestazione, non con un annullamento retroattivo.</p>
 */
public class OrderHasDeliveriesException extends ApiException {

    public OrderHasDeliveriesException(String orderNumber) {
        super(HttpStatus.CONFLICT, ApiErrorCode.ORDER_HAS_DELIVERIES,
                "L'ordine " + orderNumber + " ha consegne registrate e non può essere annullato");
    }
}
