package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Cambio di stato non previsto dalla macchina a stati del documento.
 *
 * <p>Accetta stati generici ({@link Enum}) così lo stesso errore serve le richieste di offerta e,
 * in seguito, offerte e ordini: il codice esposto al client resta uno solo.</p>
 */
public class InvalidStateTransitionException extends ApiException {

    public InvalidStateTransitionException(String reference, Enum<?> from, Enum<?> to) {
        super(HttpStatus.CONFLICT, ApiErrorCode.INVALID_STATE_TRANSITION,
                "Transizione non ammessa per " + reference + ": da " + from + " a " + to);
    }
}
