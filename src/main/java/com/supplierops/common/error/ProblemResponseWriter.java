package com.supplierops.common.error;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Scrive un {@code ProblemDetail} in risposta da un filtro di sicurezza.
 *
 * <p>I 401 e 403 generati dai filtri (token assente, scaduto, ruolo insufficiente) non passano dal
 * {@code @RestControllerAdvice}: senza questo writer Spring userebbe la entry point di default, con
 * corpo vuoto o HTML. Il JSON usa lo stesso {@link JsonMapper} dell'applicazione, quindi anche i
 * campi aggiuntivi {@code code} e {@code errors[]} hanno la stessa forma delle altre risposte.</p>
 */
@Component
public class ProblemResponseWriter {

    private final JsonMapper jsonMapper;

    public ProblemResponseWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public void write(HttpServletRequest request, HttpServletResponse response,
                      HttpStatus status, ApiErrorCode code, String detail) throws IOException {
        ProblemDetail problem = ApiProblems.create(status, code, detail, URI.create(request.getRequestURI()));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getOutputStream(), problem);
        response.flushBuffer();
    }
}
