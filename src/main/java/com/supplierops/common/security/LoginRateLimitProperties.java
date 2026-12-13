package com.supplierops.common.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametri del rate limit applicato al solo login.
 *
 * <p>I valori stanno in {@code application.yml} sotto
 * {@code supplierops.security.login-rate-limit.*} e possono essere sovrascritti nei test: così una
 * prova non deve aspettare cinque minuti per osservare la scadenza della finestra.</p>
 *
 * @param maxAttempts tentativi ammessi per coppia IP+email in una finestra (default 10)
 * @param window durata della finestra fissa (default 5 minuti)
 * @param trustForwardedFor se leggere {@code X-Forwarded-For} invece dell'IP del socket
 * @param trustedProxyCount numero di proxy fidati davanti all'applicazione (default 1)
 */
@ConfigurationProperties(prefix = "supplierops.security.login-rate-limit")
public record LoginRateLimitProperties(int maxAttempts, Duration window, boolean trustForwardedFor,
                                       int trustedProxyCount) {
}
