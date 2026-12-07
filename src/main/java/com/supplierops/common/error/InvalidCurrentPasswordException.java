package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * La password attuale inviata per il cambio password non corrisponde.
 *
 * <p>È un 400 e non un 401: la sessione è valida, ciò che non torna è un dato della richiesta.
 * Un 401 indurrebbe il client a buttare via token validi per un errore dell'utente.</p>
 */
public class InvalidCurrentPasswordException extends ApiException {

    public InvalidCurrentPasswordException() {
        super(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_CURRENT_PASSWORD, "La password attuale non è corretta");
    }
}
