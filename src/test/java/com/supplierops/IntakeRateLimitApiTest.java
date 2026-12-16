package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Rate limit dell'endpoint di intake: proprio, per IP, indipendente da quello del login.
 *
 * <p>Il contesto usa una soglia bassa (tre chiamate) perché il test non deve aspettare un minuto:
 * la scadenza della finestra è coperta dal test del limitatore con l'orologio controllato. Qui
 * interessa il comportamento HTTP — {@code 429} con {@code Retry-After} e codice stabile — e che
 * esaurire le chiamate dell'intake non blocchi il login dello stesso IP: sono due contatori
 * distinti, con numeri propri.</p>
 *
 * <p>Le chiamate usano una chiave sbagliata di proposito: il rate limit si applica prima della
 * verifica della chiave, così una pipeline impazzita non può consumare il server indovinando
 * credenziali.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "supplierops.intake.rate-limit.max-attempts=3")
class IntakeRateLimitApiTest extends AbstractApiIntegrationTest {

    private static final String BODY = """
            {"rfqNumber":"RFQ-2026-000001","supplierVatNumber":"IT11111111111","currency":"EUR",
             "validUntil":"2030-01-31",
             "lines":[{"sku":"SKU-001","unitPrice":"12.5000","leadTimeDays":7}]}
            """;

    private static final Map<String, String> HEADERS = Map.of(
            "X-Intake-Key", "chiave-sbagliata",
            "Idempotency-Key", "d".repeat(64));

    @Test
    void theIntakeLimitIsItsOwnAndDoesNotBlockTheLogin() {
        for (int attempt = 1; attempt <= 3; attempt++) {
            ApiResponse response = callIntake();
            assertThat(response.status()).as("chiamata %s: %s", attempt, response.body())
                    .isEqualTo(403);
        }

        ApiResponse blocked = callIntake();

        assertThat(blocked.status()).isEqualTo(429);
        assertThat(blocked.isProblemJson()).isTrue();
        assertThat(blocked.code()).isEqualTo("too_many_attempts");
        String retryAfter = blocked.header("Retry-After");
        assertThat(retryAfter).as("header Retry-After mancante: %s", blocked.body()).isNotBlank();
        assertThat(Long.parseLong(retryAfter)).isBetween(1L, 60L);

        // Stesso IP, altro endpoint: il rate limit del login ha il proprio contatore e risponde.
        String buyerToken = loginAs("buyer@example.com", UserRole.BUYER);
        assertThat(buyerToken).isNotBlank();
    }

    private ApiResponse callIntake() {
        return requestWithHeaders("POST", "/api/v1/intake/offers", BODY, HEADERS);
    }
}
