package com.supplierops.common.security;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Log strutturati degli eventi di sicurezza.
 *
 * <p>Non è un sistema di audit su database: è la traccia operativa che permette di capire cosa è
 * successo (tentativi di login, riuso di token, revoche, disattivazioni). Ogni riga è composta da
 * {@code security_event=<nome>} e da campi chiave=valore, facile da filtrare.</p>
 *
 * <p>Regole rispettate: nessuna password, nessun token (nemmeno hash), nessun contenuto di
 * richiesta. L'email del login fallito è ripulita da caratteri di controllo per evitare log
 * injection. Il rate limit del login vive in {@code LoginAttemptLimiter} e
 * {@code LoginRateLimitFilter}; qui restano gli eventi di sicurezza.</p>
 */
@Component
public class SecurityEventLogger {

    private static final Logger LOGGER = LoggerFactory.getLogger(SecurityEventLogger.class);

    public void loginFailed(String email) {
        LOGGER.warn("security_event=login_failed email={}", sanitize(email));
    }

    public void refreshTokenReuseDetected(UUID userId, UUID familyId) {
        LOGGER.warn("security_event=refresh_token_reuse_detected user_id={} family_id={}", userId, familyId);
    }

    public void refreshTokenFamilyRevoked(UUID userId, UUID familyId, String reason) {
        LOGGER.info("security_event=refresh_token_family_revoked user_id={} family_id={} reason={}",
                userId, familyId, reason);
    }

    public void allRefreshTokensRevoked(UUID userId, String reason) {
        LOGGER.info("security_event=refresh_tokens_revoked user_id={} reason={}", userId, reason);
    }

    public void userDeactivated(UUID userId) {
        LOGGER.warn("security_event=user_deactivated user_id={}", userId);
    }

    public void passwordChanged(UUID userId) {
        LOGGER.info("security_event=password_changed user_id={}", userId);
    }

    private static String sanitize(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', '_').replace('\n', '_');
    }
}
