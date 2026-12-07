package com.supplierops.common.security;

import java.io.IOException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.supplierops.common.error.ApiErrorCode;
import com.supplierops.common.error.ProblemResponseWriter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Risposta 401 in {@code application/problem+json} quando manca o non è valido un access token.
 *
 * <p>Sostituisce la entry point di default di Spring Security (pagina o corpo vuoto) e viene
 * usata sia dalla catena HTTP sia dal filtro del resource server. L'header
 * {@code WWW-Authenticate: Bearer} è quello previsto per un resource server JWT.</p>
 */
@Component
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ProblemResponseWriter responseWriter;

    public JsonAuthenticationEntryPoint(ProblemResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authenticationException) throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        responseWriter.write(request, response, HttpStatus.UNAUTHORIZED, ApiErrorCode.UNAUTHORIZED,
                "Autenticazione richiesta");
    }
}
