package com.supplierops.common.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Contatore in memoria dei tentativi di login, per coppia IP+email.
 *
 * <p>La finestra è fissa: il primo tentativo apre la finestra, i successivi entro
 * {@link LoginRateLimitProperties#window()} incrementano il contatore, oltre la scadenza il
 * contatore riparte. Non c'è infrastruttura esterna: con una sola istanza il contatore vive nel
 * processo e si azzera al riavvio, limite dichiarato nella documentazione.</p>
 *
 * <p>La chiave è composta da indirizzo IP e email normalizzata. Una email diversa, anche dallo
 * stesso IP, ha un contatore proprio: la regola protegge un account, non l'intero server.</p>
 */
@Component
public class LoginAttemptLimiter {

    /** Oltre questa dimensione vale la pena ripulire le finestre scadute. */
    private static final int CLEANUP_THRESHOLD = 256;

    private final Clock clock;
    private final LoginRateLimitProperties properties;
    private final ConcurrentHashMap<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    public LoginAttemptLimiter(Clock clock, LoginRateLimitProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    /**
     * Registra un tentativo e dice se deve essere rifiutato.
     *
     * @return vuoto se il tentativo è ammesso; la durata da attendere se la finestra è esaurita
     */
    public Optional<Duration> tryAcquire(String ipAddress, String email) {
        Instant now = clock.instant();
        evictExpired(now);
        String key = key(ipAddress, email);
        AttemptWindow window = attempts.compute(key, (ignored, current) -> {
            if (current == null || !now.isBefore(current.windowStart().plus(properties.window()))) {
                return new AttemptWindow(now, 1);
            }
            return new AttemptWindow(current.windowStart(), current.attempts() + 1);
        });
        if (window.attempts() > properties.maxAttempts()) {
            Duration retryAfter = Duration.between(now, window.windowStart().plus(properties.window()));
            return Optional.of(retryAfter.isNegative() || retryAfter.isZero()
                    ? Duration.ofSeconds(1)
                    : retryAfter);
        }
        return Optional.empty();
    }

    /** Un login riuscito chiude la finestra: chi conosce la password non consuma tentativi. */
    public void reset(String ipAddress, String email) {
        attempts.remove(key(ipAddress, email));
    }

    /** Espone la chiave usata, così il filtro e i test parlano della stessa coppia. */
    public static String key(String ipAddress, String email) {
        String normalizedIp = ipAddress == null || ipAddress.isBlank() ? "unknown" : ipAddress;
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
        return normalizedIp + "|" + normalizedEmail;
    }

    private void evictExpired(Instant now) {
        if (attempts.size() < CLEANUP_THRESHOLD) {
            return;
        }
        attempts.entrySet().removeIf(entry ->
                !now.isBefore(entry.getValue().windowStart().plus(properties.window())));
    }

    private record AttemptWindow(Instant windowStart, int attempts) {
    }
}
