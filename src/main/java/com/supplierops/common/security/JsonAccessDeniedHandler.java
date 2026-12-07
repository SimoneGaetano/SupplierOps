package com.supplierops.common.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.supplierops.common.error.ApiErrorCode;
import com.supplierops.common.error.ProblemResponseWriter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Risposta 403 in {@code application/problem+json} quando l'utente è autenticato ma il ruolo non
 * basta per l'operazione richiesta.
 *
 * <p>Un utente anonimo non arriva qui: {@code ExceptionTranslationFilter} usa la entry point e
 * risponde 401. Il 403 è quindi sempre "so chi sei, ma non puoi".</p>
 */
@Component
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

    private final ProblemResponseWriter responseWriter;

    public JsonAccessDeniedHandler(ProblemResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        responseWriter.write(request, response, HttpStatus.FORBIDDEN, ApiErrorCode.ACCESS_DENIED,
                "Non hai i permessi per questa operazione");
    }
}
