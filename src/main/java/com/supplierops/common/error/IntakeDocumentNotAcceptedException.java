package com.supplierops.common.error;

import java.util.List;

import org.springframework.http.HttpStatus;

/**
 * Il documento è un PDF valido ma il workflow non lo ha accettato (per esempio non è fra i
 * campioni riconosciuti dall'impronta): {@code 422}.
 *
 * <p>Nessuna offerta viene scritta e l'endpoint di intake non è stato chiamato. Il motivo del
 * rifiuto arriva nel {@code detail} e in {@code errors[]} sul campo {@code document}: il chiamante
 * non deve indovinare se il problema sia del file o del servizio.</p>
 */
public class IntakeDocumentNotAcceptedException extends ApiException {

    public IntakeDocumentNotAcceptedException(String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ApiErrorCode.INTAKE_DOCUMENT_NOT_ACCEPTED, detail,
                List.of(new ApiFieldError("document", detail)));
    }
}
