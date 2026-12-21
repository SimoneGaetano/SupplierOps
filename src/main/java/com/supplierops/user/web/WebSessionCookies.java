package com.supplierops.user.web;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.supplierops.common.security.WebAuthProperties;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Letto, scrittura e cancellazione del cookie del refresh token della sessione web.
 *
 * <p>Il cookie è {@code HttpOnly} (il JavaScript della pagina non lo vede), {@code Secure} in
 * produzione, {@code SameSite=Strict} e limitato al percorso {@code /api/v1/auth/web}: il browser lo
 * manda solo a login, refresh, logout e alla rotta di bootstrap CSRF. Tutti gli attributi stanno in
 * un unico punto, così un cambio non può lasciare la scrittura e la cancellazione diverse.</p>
 */
@Component
public class WebSessionCookies {

    /** Nome del cookie del refresh token. */
    public static final String REFRESH_COOKIE = "supplierops_refresh";

    /** Percorso del cookie: solo gli endpoint web di sessione. */
    public static final String REFRESH_COOKIE_PATH = "/api/v1/auth/web";

    private final WebAuthProperties properties;

    public WebSessionCookies(WebAuthProperties properties) {
        this.properties = properties;
    }

    /** Cookie con il refresh token appena emesso o ruotato. */
    public ResponseCookie refreshCookie(String rawToken, long maxAgeSeconds) {
        return base(rawToken)
                .maxAge(Duration.ofSeconds(Math.max(0, maxAgeSeconds)))
                .build();
    }

    /** Cookie scaduto: la cancellazione avviene con gli stessi attributi della scrittura. */
    public ResponseCookie clearedRefreshCookie() {
        return base("").maxAge(Duration.ZERO).build();
    }

    /** Valore del refresh token dalla richiesta, oppure {@code null} se il cookie manca o è vuoto. */
    public String readRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (REFRESH_COOKIE.equals(cookie.getName())) {
                String value = cookie.getValue();
                return value == null || value.isBlank() ? null : value;
            }
        }
        return null;
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH);
    }
}
