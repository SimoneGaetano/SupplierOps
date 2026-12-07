package com.supplierops.common.error;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Costruzione centralizzata dei {@code ProblemDetail} (RFC 9457).
 *
 * <p>Tutte le risposte di errore — sia quelle del {@code @RestControllerAdvice} sia quelle scritte
 * dai filtri di sicurezza (401/403) — passano da qui, così il formato è identico: status HTTP,
 * {@code title}, {@code detail}, {@code instance}, più i campi del progetto {@code code} e
 * {@code errors[]}.</p>
 */
public final class ApiProblems {

    private ApiProblems() {
    }

    public static ProblemDetail create(HttpStatus status, ApiErrorCode code, String detail, URI instance) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        if (instance != null) {
            problem.setInstance(instance);
        }
        problem.setProperty("code", code.code());
        return problem;
    }

    public static ProblemDetail withErrors(ProblemDetail problem, List<ApiFieldError> errors) {
        if (!errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }
}
