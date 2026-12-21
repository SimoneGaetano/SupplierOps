package com.supplierops.common.security;

import java.util.function.Supplier;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Gestore del token CSRF pensato per una SPA con cookie e header (doppio invio).
 *
 * <p>Il token vive in un cookie leggibile dal client ({@code XSRF-TOKEN}) e torna nell'header
 * {@code X-XSRF-TOKEN}: quel valore è in chiaro e va confrontato con il valore in chiaro del
 * cookie, quindi la risoluzione usa l'handler semplice. Quando la richiesta non porta l'header, il
 * controllo ricade sull'handler XOR (pensato per i form HTML, dove il token è reso nella pagina e
 * il mascheramento evita attacchi BREACH) e la richiesta viene rifiutata se il valore non
 * corrisponde.</p>
 */
public final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

    private final CsrfTokenRequestAttributeHandler plain = new CsrfTokenRequestAttributeHandler();
    private final CsrfTokenRequestHandler masked = new XorCsrfTokenRequestAttributeHandler();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       Supplier<CsrfToken> csrfToken) {
        masked.handle(request, response, csrfToken);
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
        String header = request.getHeader(csrfToken.getHeaderName());
        if (StringUtils.hasText(header)) {
            return plain.resolveCsrfTokenValue(request, csrfToken);
        }
        return masked.resolveCsrfTokenValue(request, csrfToken);
    }
}
