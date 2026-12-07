package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Credenziali non valide. Usata per password errata, email inesistente e utente disattivato:
 * i tre casi devono essere indistinguibili dall'esterno, altrimenti l'API diventa un oracolo per
 * scoprire quali email sono registrate o quali account sono attivi.
 */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, ApiErrorCode.INVALID_CREDENTIALS, "Credenziali non valide");
    }
}
