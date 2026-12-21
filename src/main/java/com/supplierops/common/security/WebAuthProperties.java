package com.supplierops.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametri della sessione web (cookie del refresh token).
 *
 * <p>Il cookie del refresh token nasce sempre {@code HttpOnly}, {@code SameSite=Strict} e con
 * percorso {@code /api/v1/auth/web}: lo legge solo il server, viaggia solo verso gli endpoint di
 * sessione e non accompagna navigazioni da altri siti. L'attributo {@code Secure} resta attivo in
 * produzione; è configurabile perché in sviluppo su {@code http://localhost} alcuni client HTTP
 * (per esempio curl) non rimandano un cookie {@code Secure}. Il profilo Spring {@code dev} lo
 * spegne esplicitamente.</p>
 *
 * @param cookieSecure aggiunge {@code Secure} al cookie del refresh (default {@code true})
 */
@ConfigurationProperties(prefix = "supplierops.web")
public record WebAuthProperties(boolean cookieSecure) {
}
