package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Refresh token non utilizzabile: inesistente, scaduto, revocato o di un utente disattivato.
 *
 * <p>Il client riceve sempre lo stesso codice: non si distingue il motivo, per non aiutare chi
 * prova token a caso. La reuse detection viene registrata solo nei log del server.</p>
 */
public class InvalidRefreshTokenException extends ApiException {

    public InvalidRefreshTokenException() {
        super(HttpStatus.UNAUTHORIZED, ApiErrorCode.INVALID_REFRESH_TOKEN, "Refresh token non valido");
    }
}
