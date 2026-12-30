package com.supplierops.common.error;

import java.time.Duration;

import org.springframework.http.HttpStatus;

/**
 * Troppe richieste nella finestra del rate limit: {@code 429}.
 *
 * <p>Il login e l'endpoint di intake scrivono il {@code 429} direttamente dal filtro, con
 * {@code ProblemResponseWriter}. Chi non ha un filtro davanti (l'assistente) lancia questa
 * eccezione: porta con sé l'attesa consigliata, che {@code ApiExceptionHandler} traduce
 * nell'header {@code Retry-After}. La forma della risposta resta lo stesso {@code ProblemDetail}
 * di sempre, con il codice stabile {@code too_many_attempts}.</p>
 */
public class TooManyAttemptsException extends ApiException {

    private final transient Duration retryAfter;

    public TooManyAttemptsException(Duration retryAfter, String detail) {
        super(HttpStatus.TOO_MANY_REQUESTS, ApiErrorCode.TOO_MANY_ATTEMPTS, detail);
        this.retryAfter = retryAfter == null || retryAfter.isNegative() || retryAfter.isZero()
                ? Duration.ofSeconds(1)
                : retryAfter;
    }

    /** Attesa consigliata prima di riprovare: diventa l'header {@code Retry-After} in secondi. */
    public Duration getRetryAfter() {
        return retryAfter;
    }

    /** Secondi interi (arrotondati per eccesso, minimo uno) da scrivere in {@code Retry-After}. */
    public long retryAfterSeconds() {
        return Math.max(1L, (retryAfter.toMillis() + 999) / 1000);
    }
}
