package com.supplierops.common.error;

import java.util.List;

import org.springframework.http.HttpStatus;

/**
 * Richiesta sintatticamente valida ma non accettabile (es. parametri di paginazione fuori range,
 * ordinamento su una proprietà non ammessa, PATCH senza alcun campo).
 *
 * <p>Porta con sé l'elenco dei campi problematici, così il formato resta lo stesso della
 * validazione Bean Validation.</p>
 */
public class InvalidRequestException extends ApiException {

    public InvalidRequestException(String field, String message) {
        this(List.of(new ApiFieldError(field, message)));
    }

    public InvalidRequestException(List<ApiFieldError> errors) {
        super(HttpStatus.BAD_REQUEST, ApiErrorCode.VALIDATION_FAILED, "Richiesta non valida", errors);
    }
}
