package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Modifica richiesta su un documento che non è più modificabile.
 *
 * <p>Una richiesta di offerta inviata non cambia più righe, destinatari e scadenza: il client deve
 * creare un nuovo documento o usare le azioni di chiusura e annullamento.</p>
 */
public class RfqNotEditableException extends ApiException {

    public RfqNotEditableException(String number, Enum<?> status) {
        super(HttpStatus.CONFLICT, ApiErrorCode.RFQ_NOT_EDITABLE,
                "La richiesta di offerta " + number + " non è modificabile nello stato " + status);
    }
}
