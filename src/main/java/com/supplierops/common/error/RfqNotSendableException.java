package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Invio rifiutato perché mancano i prerequisiti del documento.
 *
 * <p>Righe, almeno un fornitore invitato e una scadenza non passata sono condizioni di stato (non
 * di formato): il client ha costruito un documento incompleto, quindi la risposta è un conflitto
 * con il codice {@code rfq_not_sendable} e un messaggio che dice quale condizione manca.</p>
 */
public class RfqNotSendableException extends ApiException {

    public RfqNotSendableException(String detail) {
        super(HttpStatus.CONFLICT, ApiErrorCode.RFQ_NOT_SENDABLE, detail);
    }
}
