package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il documento non è nello stato in cui si può consegnare.
 *
 * <p>In v1 si consegna solo su un ordine approvato: prima dell'approvazione nessuno ha autorizzato
 * l'acquisto, e dopo un annullamento o un rifiuto la merce non è più attesa. La risposta è un
 * conflitto con lo stato corrente nel messaggio, perché chi registra la consegna deve poter capire
 * cosa fare senza indovinare.</p>
 */
public class OrderNotDeliverableException extends ApiException {

    public OrderNotDeliverableException(String orderNumber, String status) {
        super(HttpStatus.CONFLICT, ApiErrorCode.ORDER_NOT_DELIVERABLE,
                "L'ordine " + orderNumber + " non è consegnabile: lo stato è " + status);
    }
}
