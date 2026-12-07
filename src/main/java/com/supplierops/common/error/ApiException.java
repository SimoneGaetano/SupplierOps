package com.supplierops.common.error;

import java.util.List;

import org.springframework.http.HttpStatus;

/**
 * Eccezione applicativa che sa già come diventare un {@code ProblemDetail}.
 *
 * <p>Il service lancia l'eccezione con status, codice e messaggio; l'{@code ApiExceptionHandler}
 * è l'unico punto che la traduce in HTTP. In questo modo nessun controller deve conoscere gli
 * status e nessun service deve costruire risposte.</p>
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final ApiErrorCode code;
    private final transient List<ApiFieldError> errors;

    protected ApiException(HttpStatus status, ApiErrorCode code, String detail) {
        this(status, code, detail, List.of());
    }

    protected ApiException(HttpStatus status, ApiErrorCode code, String detail, List<ApiFieldError> errors) {
        super(detail);
        this.status = status;
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public ApiErrorCode getCode() {
        return code;
    }

    public List<ApiFieldError> getErrors() {
        return errors;
    }
}
