package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Offerta che non può essere presentata o selezionata perché le manca un requisito.
 *
 * <p>Due casi, lo stesso codice: non copre tutte le righe della richiesta, oppure non dichiara una
 * validità. In entrambi i casi il documento esiste ma è incompleto, quindi il client deve
 * completarlo — non correggere un formato.</p>
 */
public class OfferIncompleteException extends ApiException {

    public OfferIncompleteException(String detail) {
        super(HttpStatus.CONFLICT, ApiErrorCode.OFFER_INCOMPLETE, detail);
    }
}
