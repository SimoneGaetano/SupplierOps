package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Rate limit del login: dieci tentativi, l'undicesimo bloccato, conteggio per IP+email.
 *
 * <p>Il contesto usa la soglia reale (le altre classi la alzano per non farsi disturbare dal
 * contatore condiviso). Il test non aspetta cinque minuti: la scadenza della finestra è coperta da
 * {@code LoginAttemptLimiterTest} con un orologio controllato, qui interessa il comportamento HTTP.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "supplierops.security.login-rate-limit.max-attempts=10")
class LoginRateLimitApiTest extends AbstractApiIntegrationTest {

    private static final String WRONG_PASSWORD = "password-sbagliata";

    @Test
    void tenAttemptsAreAllowedAndTheEleventhIsBlocked() {
        String email = uniqueEmail("blocked");
        createUser(email, UserRole.BUYER);

        for (int attempt = 0; attempt < 10; attempt++) {
            ApiResponse response = login(email, WRONG_PASSWORD);
            assertThat(response.status()).as("tentativo %s: %s", attempt + 1, response.body())
                    .isEqualTo(401);
            assertThat(response.code()).isEqualTo("invalid_credentials");
        }

        ApiResponse blocked = login(email, WRONG_PASSWORD);

        assertThat(blocked.status()).isEqualTo(429);
        assertThat(blocked.isProblemJson()).isTrue();
        assertThat(blocked.code()).isEqualTo("too_many_attempts");
        String retryAfter = blocked.header("Retry-After");
        assertThat(retryAfter).as("header Retry-After mancante: %s", blocked.body()).isNotBlank();
        assertThat(Long.parseLong(retryAfter)).isBetween(1L, 300L);
        assertThat(blocked.body().toLowerCase(java.util.Locale.ROOT)).doesNotContain("password");
    }

    @Test
    void countersArePerEmailAndASuccessfulLoginClosesTheWindow() {
        String blockedEmail = uniqueEmail("blocked");
        createUser(blockedEmail, UserRole.BUYER);
        for (int attempt = 0; attempt < 10; attempt++) {
            assertThat(login(blockedEmail, WRONG_PASSWORD).status()).isEqualTo(401);
        }
        assertThat(login(blockedEmail, WRONG_PASSWORD).status()).isEqualTo(429);

        // Stesso IP, email diversa: il contatore dell'altra email non è stato consumato.
        String otherEmail = uniqueEmail("other");
        createUser(otherEmail, UserRole.BUYER);
        ApiResponse otherLogin = login(otherEmail, DEFAULT_PASSWORD);
        assertThat(otherLogin.status()).as("login di un'altra email: %s", otherLogin.body())
                .isEqualTo(200);

        // Un login riuscito azzera la propria finestra: il tentativo successivo non è il 429.
        String resetEmail = uniqueEmail("reset");
        createUser(resetEmail, UserRole.BUYER);
        for (int attempt = 0; attempt < 9; attempt++) {
            assertThat(login(resetEmail, WRONG_PASSWORD).status()).isEqualTo(401);
        }
        assertThat(login(resetEmail, DEFAULT_PASSWORD).status()).isEqualTo(200);
        assertThat(login(resetEmail, WRONG_PASSWORD).status()).isEqualTo(401);
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }
}
