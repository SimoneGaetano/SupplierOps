package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il file caricato supera il limite consentito: {@code 413}.
 *
 * <p>Vale sia per il controllo del service (un PDF oltre 1 MB) sia per il limite multipart di
 * Spring ({@code MaxUploadSizeExceededException}): nei due casi la risposta resta un
 * {@code ProblemDetail} con lo stesso codice stabile, mai un {@code 500}.</p>
 */
public class PayloadTooLargeException extends ApiException {

    public PayloadTooLargeException(String detail) {
        super(HttpStatus.PAYLOAD_TOO_LARGE, ApiErrorCode.PAYLOAD_TOO_LARGE, detail);
    }
}
