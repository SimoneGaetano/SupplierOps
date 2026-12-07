package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/** Risorsa richiesta inesistente (es. utente per id). */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, ApiErrorCode.NOT_FOUND, detail);
    }
}
