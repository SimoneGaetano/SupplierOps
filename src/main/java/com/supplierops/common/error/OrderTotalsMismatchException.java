package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * I totali memorizzati sull'ordine non corrispondono alla somma delle sue righe.
 *
 * <p>I totali dell'ordine sono memorizzati, quindi possono invecchiare o essere alterati; prima di
 * sottoporlo ad approvazione e prima di approvarlo vengono ricalcolati. Se non tornano, il documento
 * non è affidabile e l'operazione si ferma invece di approvare un importo sbagliato.</p>
 */
public class OrderTotalsMismatchException extends ApiException {

    public OrderTotalsMismatchException(String orderNumber) {
        super(HttpStatus.CONFLICT, ApiErrorCode.ORDER_TOTALS_MISMATCH,
                "I totali dell'ordine " + orderNumber + " non corrispondono alle sue righe");
    }
}
