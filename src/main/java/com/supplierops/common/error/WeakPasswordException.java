package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/** Password che non rispetta la policy (lunghezza minima o massima). */
public class WeakPasswordException extends ApiException {

    public WeakPasswordException(String detail) {
        super(HttpStatus.BAD_REQUEST, ApiErrorCode.WEAK_PASSWORD, detail);
    }
}
