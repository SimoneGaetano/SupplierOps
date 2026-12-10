package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * L'offerta indicata ha già prodotto un ordine.
 *
 * <p>Un'offerta si ordina una volta sola: il vincolo unico su {@code offer_id} resta l'ultima
 * difesa, questo errore serve a dirlo in modo leggibile prima che il database lo imponga.</p>
 */
public class OrderAlreadyExistsException extends ApiException {

    public OrderAlreadyExistsException(String documentReference) {
        super(HttpStatus.CONFLICT, ApiErrorCode.ORDER_ALREADY_EXISTS,
                "L'offerta della richiesta " + documentReference + " ha già un ordine");
    }
}
