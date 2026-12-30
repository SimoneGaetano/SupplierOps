package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Matrice di sicurezza: casi tabellari su tutte le aree.
 *
 * <p>Per ogni endpoint protetto si verifica il <strong>401</strong> anonimo; per ogni area con una
 * scrittura riservata si verifica il <strong>403</strong> di un ruolo sbagliato (VIEWER o BUYER).
 * I report sono l'eccezione strutturale: sono in sola lettura per tutti i ruoli autenticati, quindi
 * un 403 non esiste; si verifica invece che il VIEWER legga e che una scrittura risponda 405.
 * health/info sono pubblici e health non espone i componenti.</p>
 *
 * <p>I token sono creati una volta per classe: dopo il truncate di ogni test l'utente sparisce dal
 * database, ma il JWT resta valido e il filtro di sicurezza lo valuta prima di qualunque lookup.</p>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SecurityMatrixApiTest extends AbstractApiIntegrationTest {

    private static final String ID = UUID.randomUUID().toString();

    private Map<UserRole, String> tokens;

    @BeforeAll
    void createTokens() {
        tokens = Map.of(
                UserRole.ADMIN, loginAs("matrix-admin@example.com", UserRole.ADMIN),
                UserRole.PROCUREMENT_MANAGER,
                loginAs("matrix-pm@example.com", UserRole.PROCUREMENT_MANAGER),
                UserRole.BUYER, loginAs("matrix-buyer@example.com", UserRole.BUYER),
                UserRole.VIEWER, loginAs("matrix-viewer@example.com", UserRole.VIEWER));
    }

    static Stream<Arguments> protectedEndpoints() {
        return Stream.of(
                Arguments.of("GET", "/api/v1/auth/me", null),
                Arguments.of("PUT", "/api/v1/users/me/password", "{}"),
                Arguments.of("PATCH", "/api/v1/users/me", "{}"),
                Arguments.of("GET", "/api/v1/users/me/preferences", null),
                Arguments.of("PATCH", "/api/v1/users/me/preferences", "{}"),
                Arguments.of("GET", "/api/v1/users/me/sessions", null),
                Arguments.of("DELETE", "/api/v1/users/me/sessions/" + ID, null),
                Arguments.of("DELETE", "/api/v1/users/me/sessions/others", null),
                Arguments.of("GET", "/api/v1/users", null),
                Arguments.of("POST", "/api/v1/users", "{}"),
                Arguments.of("PATCH", "/api/v1/users/" + ID, "{}"),
                Arguments.of("GET", "/api/v1/suppliers", null),
                Arguments.of("GET", "/api/v1/suppliers/" + ID, null),
                Arguments.of("POST", "/api/v1/suppliers", "{}"),
                Arguments.of("PATCH", "/api/v1/suppliers/" + ID, "{}"),
                Arguments.of("POST", "/api/v1/suppliers/" + ID + "/contacts", "{}"),
                Arguments.of("PATCH", "/api/v1/suppliers/" + ID + "/contacts/" + ID, "{}"),
                Arguments.of("DELETE", "/api/v1/suppliers/" + ID + "/contacts/" + ID, null),
                Arguments.of("GET", "/api/v1/products", null),
                Arguments.of("GET", "/api/v1/products/" + ID, null),
                Arguments.of("POST", "/api/v1/products", "{}"),
                Arguments.of("PATCH", "/api/v1/products/" + ID, "{}"),
                Arguments.of("GET", "/api/v1/rfqs", null),
                Arguments.of("GET", "/api/v1/rfqs/" + ID, null),
                Arguments.of("POST", "/api/v1/rfqs", "{}"),
                Arguments.of("PUT", "/api/v1/rfqs/" + ID, "{}"),
                Arguments.of("PUT", "/api/v1/rfqs/" + ID + "/lines", "{}"),
                Arguments.of("PUT", "/api/v1/rfqs/" + ID + "/suppliers", "{}"),
                Arguments.of("POST", "/api/v1/rfqs/" + ID + "/send", null),
                Arguments.of("POST", "/api/v1/rfqs/" + ID + "/close", null),
                Arguments.of("POST", "/api/v1/rfqs/" + ID + "/cancel", null),
                Arguments.of("POST", "/api/v1/rfqs/" + ID + "/offers", "{}"),
                Arguments.of("GET", "/api/v1/rfqs/" + ID + "/offers", null),
                Arguments.of("GET", "/api/v1/rfqs/" + ID + "/offers/comparison", null),
                Arguments.of("POST", "/api/v1/rfqs/" + ID + "/selection", "{}"),
                Arguments.of("GET", "/api/v1/offers/" + ID, null),
                Arguments.of("PUT", "/api/v1/offers/" + ID, "{}"),
                Arguments.of("PUT", "/api/v1/offers/" + ID + "/lines", "{}"),
                Arguments.of("POST", "/api/v1/offers/" + ID + "/submit", null),
                Arguments.of("POST", "/api/v1/offers/" + ID + "/withdraw", null),
                Arguments.of("GET", "/api/v1/orders", null),
                Arguments.of("GET", "/api/v1/orders/" + ID, null),
                Arguments.of("POST", "/api/v1/orders", "{}"),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/submit", null),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/approve", null),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/reject", "{}"),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/cancel", null),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/deliveries", "{}"),
                Arguments.of("GET", "/api/v1/orders/" + ID + "/deliveries", null),
                Arguments.of("GET", "/api/v1/deliveries/" + ID, null),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/incidents", "{}"),
                Arguments.of("GET", "/api/v1/orders/" + ID + "/incidents", null),
                Arguments.of("GET", "/api/v1/incidents", null),
                Arguments.of("GET", "/api/v1/incidents/" + ID, null),
                Arguments.of("POST", "/api/v1/incidents/" + ID + "/resolve", "{}"),
                Arguments.of("POST", "/api/v1/incidents/" + ID + "/reject", "{}"),
                Arguments.of("GET", "/api/v1/reports/suppliers", null),
                Arguments.of("GET", "/api/v1/reports/suppliers/" + ID, null),
                Arguments.of("GET", "/api/v1/search?q=ronchi", null),
                // Endpoint di intake: la chiave API non c'è, quindi il filtro risponde 401.
                Arguments.of("POST", "/api/v1/intake/offers", "{}"),
                Arguments.of("GET", "/api/v1/intake/bridge", null),
                Arguments.of("POST", "/api/v1/intake/bridge/offers", "{}"),
                // Assistente in sola lettura: stato e domanda sono per gli utenti autenticati.
                Arguments.of("GET", "/api/v1/assistant/status", null),
                Arguments.of("POST", "/api/v1/assistant/chat", "{}"));
    }

    @ParameterizedTest(name = "{0} {1} senza token")
    @MethodSource("protectedEndpoints")
    void everyProtectedEndpointRejectsAnonymous(String method, String path, String body) {
        ApiResponse response = request(method, path, body, null);

        assertThat(response.status()).as("%s %s: %s", method, path, response.body()).isEqualTo(401);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("unauthorized");
    }

    static Stream<Arguments> forbiddenCases() {
        return Stream.of(
                Arguments.of("GET", "/api/v1/users", null, UserRole.BUYER),
                Arguments.of("POST", "/api/v1/suppliers", "{}", UserRole.VIEWER),
                Arguments.of("POST", "/api/v1/products", "{}", UserRole.VIEWER),
                Arguments.of("POST", "/api/v1/rfqs", "{}", UserRole.VIEWER),
                Arguments.of("POST", "/api/v1/rfqs/" + ID + "/offers", "{}", UserRole.VIEWER),
                Arguments.of("POST", "/api/v1/orders", "{}", UserRole.VIEWER),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/approve", null, UserRole.BUYER),
                Arguments.of("POST", "/api/v1/orders/" + ID + "/deliveries", "{}", UserRole.VIEWER),
                Arguments.of("POST", "/api/v1/incidents/" + ID + "/resolve", "{}", UserRole.VIEWER),
                // Il ponte di intake si usa con i ruoli che creano offerte: VIEWER e ADMIN no.
                Arguments.of("POST", "/api/v1/intake/bridge/offers", "{}", UserRole.VIEWER),
                Arguments.of("POST", "/api/v1/intake/bridge/offers", "{}", UserRole.ADMIN));
    }

    @ParameterizedTest(name = "{0} {1} come {3}")
    @MethodSource("forbiddenCases")
    void everyWriteAreaRejectsTheWrongRole(String method, String path, String body, UserRole role) {
        ApiResponse response = request(method, path, body, tokens.get(role));

        assertThat(response.status()).as("%s %s: %s", method, path, response.body()).isEqualTo(403);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("access_denied");
    }

    @Test
    void theIntakeBridgeStatusIsReadableByEveryRoleAndDisabledByDefault() {
        for (UserRole role : UserRole.values()) {
            ApiResponse response = get("/api/v1/intake/bridge", tokens.get(role));

            assertThat(response.status()).as("GET /api/v1/intake/bridge come %s", role).isEqualTo(200);
            assertThat(response.json().get("enabled").asBoolean()).isFalse();
            assertThat(response.body()).doesNotContain("http");
        }
    }

    @Test
    void theIntakeBridgeRefusesUploadsWhenNoWebhookIsConfigured() {
        byte[] pdf = "%PDF-1.4\n% documento di prova\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

        for (UserRole role : new UserRole[] {UserRole.BUYER, UserRole.PROCUREMENT_MANAGER}) {
            ApiResponse response = uploadFile("/api/v1/intake/bridge/offers", "file", "documento.pdf",
                    pdf, tokens.get(role));

            assertThat(response.status()).as("upload come %s: %s", role, response.body()).isEqualTo(503);
            assertThat(response.isProblemJson()).isTrue();
            assertThat(response.code()).isEqualTo("intake_bridge_not_configured");
        }
    }

    @Test
    void reportsAreReadableByViewerAndHaveNoWriteSurface() {
        String viewer = tokens.get(UserRole.VIEWER);

        assertThat(get("/api/v1/reports/suppliers", viewer).status()).isEqualTo(200);
        ApiResponse write = post("/api/v1/reports/suppliers", "{}", viewer);
        assertThat(write.status()).isEqualTo(405);
        assertThat(write.code()).isEqualTo("method_not_allowed");
    }

    @Test
    void publicEntryPointsAreNotProtectedButHaveTheirOwnErrors() {
        String unknownEmail = "public-" + UUID.randomUUID() + "@example.com";

        ApiResponse login = login(unknownEmail, "password-sbagliata");
        assertThat(login.status()).isEqualTo(401);
        assertThat(login.code()).isEqualTo("invalid_credentials");

        ApiResponse refresh = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", "token-inesistente")), null);
        assertThat(refresh.status()).isEqualTo(401);
        assertThat(refresh.code()).isEqualTo("invalid_refresh_token");

        ApiResponse logout = post("/api/v1/auth/logout",
                body(Map.of("refreshToken", "token-inesistente")), null);
        assertThat(logout.status()).isEqualTo(204);
    }

    @Test
    void healthAndInfoArePublicAndHealthExposesNoDetails() {
        ApiResponse health = get("/actuator/health", null);
        assertThat(health.status()).isEqualTo(200);
        assertThat(health.json().size()).isEqualTo(1);
        assertThat(health.json().get("status").asString()).isEqualTo("UP");
        assertThat(health.json().has("components")).isFalse();

        assertThat(get("/actuator/info", null).status()).isEqualTo(200);

        // Gli altri endpoint actuator non sono esposti e non sono pubblici.
        assertThat(get("/actuator/env", null).status()).isEqualTo(401);
    }
}