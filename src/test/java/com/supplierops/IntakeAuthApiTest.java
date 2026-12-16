package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Autenticazione dell'endpoint di intake: chiave API dedicata, non token utente.
 *
 * <p>L'endpoint non è pubblico e non è nemmeno un endpoint per persone: la credenziale è una
 * chiave nell'header {@code X-Intake-Key}. I casi verificano le risposte del filtro prima di
 * qualunque lavoro sui dati — {@code 401} se la chiave manca, {@code 403} se è sbagliata,
 * {@code 400} se manca la chiave di idempotenza, {@code 415} se il corpo non è JSON — e che un
 * token utente valido non apra la strada: un buyer non deve poter usare la propria sessione al
 * posto della pipeline, né la pipeline deve avere i permessi di un buyer.</p>
 *
 * <p>Ogni rifiuto lascia il database senza offerte: la guardia sta davanti al controller, quindi
 * non esiste un percorso in cui una chiamata non autorizzata arriva a scrivere.</p>
 */
class IntakeAuthApiTest extends AbstractApiIntegrationTest {

    private static final String BODY = """
            {"rfqNumber":"RFQ-2026-000001","supplierVatNumber":"IT11111111111","currency":"EUR",
             "validUntil":"2030-01-31",
             "lines":[{"sku":"SKU-001","unitPrice":"12.5000","leadTimeDays":7}]}
            """;

    private static final String IDEMPOTENCY_KEY = "b".repeat(64);

    @Value("${supplierops.intake.api-key}")
    private String intakeKey;

    @Test
    void withoutTheIntakeKeyTheAnswerIsUnauthorized() {
        ApiResponse response = requestWithHeaders("POST", "/api/v1/intake/offers", BODY,
                Map.of("Idempotency-Key", IDEMPOTENCY_KEY));

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("unauthorized");
        assertThat(detailOf(response)).contains("X-Intake-Key");
        assertThat(offers()).isZero();
    }

    @Test
    void aWrongIntakeKeyIsForbidden() {
        ApiResponse response = requestWithHeaders("POST", "/api/v1/intake/offers", BODY,
                Map.of("X-Intake-Key", intakeKey + "-sbagliata",
                        "Idempotency-Key", IDEMPOTENCY_KEY));

        assertThat(response.status()).isEqualTo(403);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("access_denied");
        assertThat(offers()).isZero();
    }

    @Test
    void aUserTokenIsNotACredentialForTheIntake() {
        String buyer = loginAs("buyer@example.com", UserRole.BUYER);

        ApiResponse withoutKey = post("/api/v1/intake/offers", BODY, buyer);
        assertThat(withoutKey.status()).as("token utente senza chiave: %s", withoutKey.body())
                .isEqualTo(401);

        ApiResponse withWrongKey = requestWithHeaders("POST", "/api/v1/intake/offers", BODY,
                Map.of("Authorization", "Bearer " + buyer, "X-Intake-Key", "chiave-sbagliata",
                        "Idempotency-Key", IDEMPOTENCY_KEY));
        assertThat(withWrongKey.status()).isEqualTo(403);
        assertThat(offers()).isZero();
    }

    @Test
    void withoutTheIdempotencyKeyTheAnswerIsBadRequest() {
        ApiResponse response = requestWithHeaders("POST", "/api/v1/intake/offers", BODY,
                Map.of("X-Intake-Key", intakeKey));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("validation_failed");
        assertThat(detailOf(response)).contains("Idempotency-Key");
        assertThat(offers()).isZero();
    }

    @Test
    void anIdempotencyKeyLongerThanTheColumnIsRejected() {
        ApiResponse response = requestWithHeaders("POST", "/api/v1/intake/offers", BODY,
                Map.of("X-Intake-Key", intakeKey, "Idempotency-Key", "c".repeat(65)));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("validation_failed");
        assertThat(detailOf(response)).contains("64");
        assertThat(offers()).isZero();
    }

    @Test
    void aBodyThatIsNotJsonIsUnsupportedMediaType() {
        Map<String, String> headers = new HashMap<>();
        headers.put("X-Intake-Key", intakeKey);
        headers.put("Idempotency-Key", IDEMPOTENCY_KEY);
        headers.put("Content-Type", "text/plain");

        ApiResponse response = requestWithHeaders("POST", "/api/v1/intake/offers", BODY, headers);

        assertThat(response.status()).isEqualTo(415);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("unsupported_media_type");
        assertThat(offers()).isZero();
    }

    @Test
    void aBodyThatIsNotJsonObjectIsAProblemOfTheContract() {
        Map<String, String> headers = new HashMap<>();
        headers.put("X-Intake-Key", intakeKey);
        headers.put("Idempotency-Key", IDEMPOTENCY_KEY);

        ApiResponse response = requestWithHeaders("POST", "/api/v1/intake/offers", "[]", headers);

        assertThat(response.status()).isEqualTo(422);
        assertThat(response.code()).isEqualTo("intake_validation_failed");
        assertThat(response.json().get("errors").get(0).get("field").asString()).isEqualTo("body");
        assertThat(offers()).isZero();
    }

    private int offers() {
        return jdbcTemplate.queryForObject("select count(*) from offer", Integer.class);
    }
}
