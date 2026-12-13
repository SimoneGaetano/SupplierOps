package com.supplierops.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/**
 * Il contatore del login: soglia, chiave, azzeramento e scadenza della finestra.
 *
 * <p>Il tempo è un {@link Clock} controllato dal test: la finestra di cinque minuti si supera
 * spostando l'orologio, non aspettando.</p>
 */
class LoginAttemptLimiterTest {

    private static final String IP = "203.0.113.7";
    private static final String EMAIL = "utente@example.com";

    @Test
    void theWindowAllowsTheConfiguredAttemptsAndThenBlocks() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock,
                new LoginRateLimitProperties(2, Duration.ofMinutes(5), false, 1));

        assertThat(limiter.tryAcquire(IP, EMAIL)).isEmpty();
        assertThat(limiter.tryAcquire(IP, EMAIL)).isEmpty();
        assertThat(limiter.tryAcquire(IP, EMAIL)).contains(Duration.ofMinutes(5));

        // Un'altra email dallo stesso IP ha un contatore indipendente.
        assertThat(limiter.tryAcquire(IP, "altro@example.com")).isEmpty();

        limiter.reset(IP, EMAIL);
        assertThat(limiter.tryAcquire(IP, EMAIL)).isEmpty();
    }

    @Test
    void anExpiredWindowStartsAgainWithoutWaiting() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock,
                new LoginRateLimitProperties(1, Duration.ofMinutes(5), false, 1));

        assertThat(limiter.tryAcquire(IP, EMAIL)).isEmpty();
        assertThat(limiter.tryAcquire(IP, EMAIL)).isPresent();

        clock.advance(Duration.ofMinutes(5).plusSeconds(1));

        assertThat(limiter.tryAcquire(IP, EMAIL)).isEmpty();
    }

    @Test
    void keysNormalizeEmailAndKeepDifferentAddressesSeparate() {
        assertThat(LoginAttemptLimiter.key(IP, "  A@Example.COM "))
                .isEqualTo(IP + "|a@example.com");
        assertThat(LoginAttemptLimiter.key("198.51.100.9", "a@example.com"))
                .isNotEqualTo(LoginAttemptLimiter.key(IP, "a@example.com"));
    }

    /** Orologio spostabile: stessa API di {@link Clock#systemUTC()}, tempo controllato. */
    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
