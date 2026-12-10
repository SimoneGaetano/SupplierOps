package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * L'ordine non ha le righe necessarie per essere sottoposto ad approvazione.
 *
 * <p>È un conflitto sul contenuto del documento, non sullo stato: l'ordine esiste, ma così com'è
 * non rappresenta nulla da approvare.</p>
 */
public class OrderNotSubmittableException extends ApiException {

    public OrderNotSubmittableException(String orderNumber, String reason) {
        super(HttpStatus.CONFLICT, ApiErrorCode.ORDER_NOT_SUBMITTABLE,
                "L'ordine " + orderNumber + " non può essere inviato in approvazione: " + reason);
    }
}
