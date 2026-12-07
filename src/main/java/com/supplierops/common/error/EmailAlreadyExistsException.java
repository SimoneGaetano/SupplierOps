package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/** Email già registrata: conflitto con il vincolo unico di {@code app_user}. */
public class EmailAlreadyExistsException extends ApiException {

    public EmailAlreadyExistsException(String email) {
        super(HttpStatus.CONFLICT, ApiErrorCode.EMAIL_ALREADY_EXISTS, "Esiste già un utente con email " + email);
    }
}
