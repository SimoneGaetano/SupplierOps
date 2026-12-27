package com.supplierops.user.web;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.common.error.InvalidRefreshTokenException;
import com.supplierops.user.dto.LoginRequest;
import com.supplierops.user.dto.TokenResponse;
import com.supplierops.user.dto.WebTokenResponse;
import com.supplierops.user.service.AuthService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * Sessione web della SPA: login, refresh, logout e bootstrap del token CSRF.
 *
 * <p>È lo stesso meccanismo di {@link AuthController} (refresh token opaco di 7 giorni, rotazione,
 * riuso che revoca la famiglia), con il refresh spostato in un cookie {@code HttpOnly}. L'access
 * token resta nel corpo della risposta e il client lo tiene in memoria. Il refresh token non compare
 * mai nel corpo: chi legge il JSON non può copiarlo in storage.</p>
 *
 * <p>CSRF: login e bootstrap sono senza token (al login il cookie non esiste ancora; il bootstrap
 * serve a crearlo), mentre refresh e logout pretendono il token a doppio invio — cookie
 * {@code XSRF-TOKEN} leggibile dal client e header {@code X-XSRF-TOKEN} con lo stesso valore. Il
 * controllo avviene nel filtro di sicurezza, prima del controller. Gli endpoint storici con il
 * refresh token nel corpo restano invariati per Swagger e gli altri client.</p>
 */
@RestController
@RequestMapping("/api/v1/auth/web")
@Tag(name = "Autenticazione web", description = "Sessione del browser: refresh in cookie HttpOnly, access token nel corpo, CSRF a doppio invio")
public class WebAuthController {

    private final AuthService authService;
    private final WebSessionCookies cookies;
    private final CsrfTokenRepository csrfTokenRepository;

    public WebAuthController(AuthService authService, WebSessionCookies cookies,
                             CsrfTokenRepository csrfTokenRepository) {
        this.authService = authService;
        this.cookies = cookies;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    /** Verifica le credenziali, mette il refresh nel cookie e restituisce il solo access token. */
    @PostMapping("/login")
    WebTokenResponse login(@Valid @RequestBody LoginRequest request,
                           @RequestHeader(value = "User-Agent", required = false) String userAgent,
                           HttpServletRequest httpRequest, HttpServletResponse response) {
        TokenResponse tokens = authService.login(request, userAgent);
        response.addHeader(HttpHeaders.SET_COOKIE,
                cookies.refreshCookie(tokens.refreshToken(), tokens.refreshTokenExpiresIn()).toString());
        issueCsrfToken(httpRequest, response);
        return accessToken(tokens);
    }

    /** Ruota il refresh letto dal cookie e restituisce un nuovo access token; senza cookie → 401. */
    @PostMapping("/refresh")
    WebTokenResponse refresh(@RequestHeader(value = "User-Agent", required = false) String userAgent,
                             HttpServletRequest httpRequest, HttpServletResponse response) {
        String rawToken = cookies.readRefreshToken(httpRequest);
        if (rawToken == null) {
            throw new InvalidRefreshTokenException();
        }
        TokenResponse tokens = authService.refresh(rawToken, userAgent);
        response.addHeader(HttpHeaders.SET_COOKIE,
                cookies.refreshCookie(tokens.refreshToken(), tokens.refreshTokenExpiresIn()).toString());
        issueCsrfToken(httpRequest, response);
        return accessToken(tokens);
    }

    /**
     * Revoca la famiglia del refresh presente nel cookie e cancella i cookie di sessione.
     *
     * <p>Risponde {@code 204} anche senza cookie (o con un token sconosciuto): il logout non è un
     * oracolo sulla validità dei token, come l'endpoint storico.</p>
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest httpRequest, HttpServletResponse response) {
        String rawToken = cookies.readRefreshToken(httpRequest);
        if (rawToken != null) {
            authService.logout(rawToken);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, cookies.clearedRefreshCookie().toString());
        csrfTokenRepository.saveToken(null, httpRequest, response);
    }

    /**
     * Rotte di bootstrap: emette il cookie CSRF leggibile dal client senza autenticare nulla.
     *
     * <p>Serve dopo un ricaricamento della pagina in cui esiste ancora il cookie del refresh ma non
     * quello del CSRF: senza token il refresh sarebbe rifiutato con {@code 403}. Un token CSRF non è
     * una credenziale: da solo non apre nulla.</p>
     */
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(HttpServletRequest httpRequest, HttpServletResponse response) {
        issueCsrfToken(httpRequest, response);
    }

    private void issueCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken existing = csrfTokenRepository.loadToken(request);
        CsrfToken token = existing != null ? existing : csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(token, request, response);
    }

    private static WebTokenResponse accessToken(TokenResponse tokens) {
        return new WebTokenResponse(tokens.accessToken(), tokens.tokenType(), tokens.expiresIn());
    }
}
