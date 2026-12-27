package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * Sessioni attive dell'utente autenticato: elenco con la sessione corrente, revoca di una sola
 * sessione, revoca di tutte le altre, e effetto del cambio password.
 *
 * <p>La «sessione» è la famiglia di refresh token: un login apre una famiglia, la rotazione la
 * conserva. La sessione corrente arriva dal claim {@code sid} dell'access token. Le prove di
 * sicurezza verificano che una sessione altrui non si possa revocare (404, non 403) e che token e
 * hash non compaiano mai nelle risposte.</p>
 */
class UserSessionsApiTest extends AbstractApiIntegrationTest {

    private static final String EMAIL = "sessions-buyer@example.com";

    private ApiResponse loginWithAgent(String email, String userAgent) {
        return requestWithHeaders("POST", "/api/v1/auth/login",
                body(Map.of("email", email, "password", DEFAULT_PASSWORD)),
                Map.of("User-Agent", userAgent));
    }

    private ApiResponse refreshWith(String refreshToken) {
        return post("/api/v1/auth/refresh", body(Map.of("refreshToken", refreshToken)), null);
    }

    private ApiResponse refreshWithAgent(String refreshToken, String userAgent) {
        return requestWithHeaders("POST", "/api/v1/auth/refresh",
                body(Map.of("refreshToken", refreshToken)), Map.of("User-Agent", userAgent));
    }

    private static JsonNode sessionByAgent(JsonNode sessions, String userAgent) {
        for (JsonNode session : sessions) {
            if (userAgent.equals(session.get("userAgent").asString())) {
                return session;
            }
        }
        throw new AssertionError("Sessione non trovata per lo User-Agent " + userAgent + ": " + sessions);
    }

    private static String accessToken(ApiResponse login) {
        assertThat(login.status()).as("corpo: %s", login.body()).isEqualTo(200);
        return login.json().get("accessToken").asString();
    }

    @Test
    void listShowsTheActiveSessionsWithTheCurrentOneAndWithoutSecrets() {
        createUser(EMAIL, UserRole.BUYER);
        ApiResponse first = loginWithAgent(EMAIL, "BrowserUno/1.0");
        loginWithAgent(EMAIL, "BrowserDue/2.0");
        String access = accessToken(first);
        String rawRefresh = first.json().get("refreshToken").asString();

        ApiResponse response = get("/api/v1/users/me/sessions", access);

        assertThat(response.status()).as("corpo: %s", response.body()).isEqualTo(200);
        JsonNode sessions = response.json();
        assertThat(sessions.isArray()).isTrue();
        assertThat(sessions.size()).isEqualTo(2);
        assertThat(response.body())
                .doesNotContain(rawRefresh)
                .doesNotContain("tokenHash")
                .doesNotContain("token_hash");

        JsonNode current = sessionByAgent(sessions, "BrowserUno/1.0");
        JsonNode other = sessionByAgent(sessions, "BrowserDue/2.0");
        assertThat(current.get("current").asBoolean()).isTrue();
        assertThat(other.get("current").asBoolean()).isFalse();
        assertThat(current.get("id").asString()).isNotBlank().isNotEqualTo(other.get("id").asString());
        assertThat(current.get("createdAt").asString()).isNotBlank();
        assertThat(current.get("lastUsedAt").asString()).isNotBlank();
        assertThat(current.get("expiresAt").asString()).isNotBlank();
    }

    @Test
    void refreshKeepsOneSessionPerFamilyAndMovesLastUsedAt() {
        createUser(EMAIL, UserRole.BUYER);
        ApiResponse login = loginWithAgent(EMAIL, "BrowserUno/1.0");
        String refresh = login.json().get("refreshToken").asString();
        JsonNode before = sessionByAgent(get("/api/v1/users/me/sessions", accessToken(login)).json(),
                "BrowserUno/1.0");

        ApiResponse rotated = refreshWithAgent(refresh, "BrowserUno/1.0");

        assertThat(rotated.status()).as("corpo: %s", rotated.body()).isEqualTo(200);
        ApiResponse after = get("/api/v1/users/me/sessions", rotated.json().get("accessToken").asString());
        assertThat(after.json().size()).isEqualTo(1);
        JsonNode session = after.json().get(0);
        assertThat(session.get("id").asString()).isEqualTo(before.get("id").asString());
        assertThat(session.get("current").asBoolean()).isTrue();
        assertThat(session.get("userAgent").asString()).isEqualTo("BrowserUno/1.0");
        assertThat(session.get("createdAt").asString()).isEqualTo(before.get("createdAt").asString());
        assertThat(Instant.parse(session.get("lastUsedAt").asString()))
                .isAfterOrEqualTo(Instant.parse(before.get("lastUsedAt").asString()));
    }

    @Test
    void revokeOneSessionAnswers404ForForeignOrUnknownSessionsAnd204ForOwnOnes() {
        createUser(EMAIL, UserRole.BUYER);
        createUser("other-sessions@example.com", UserRole.BUYER);
        ApiResponse first = loginWithAgent(EMAIL, "BrowserUno/1.0");
        ApiResponse second = loginWithAgent(EMAIL, "BrowserDue/2.0");
        ApiResponse foreignLogin = loginWithAgent("other-sessions@example.com", "Altro/1.0");
        String access = accessToken(first);
        String foreignAccess = accessToken(foreignLogin);

        JsonNode sessions = get("/api/v1/users/me/sessions", access).json();
        String secondId = sessionByAgent(sessions, "BrowserDue/2.0").get("id").asString();
        String foreignSessionId = get("/api/v1/users/me/sessions", foreignAccess)
                .json().get(0).get("id").asString();

        // Una sessione di un altro utente non esiste per chi chiede: 404, non 403 e nessun effetto.
        ApiResponse foreign = delete("/api/v1/users/me/sessions/" + foreignSessionId, access);
        assertThat(foreign.status()).isEqualTo(404);
        assertThat(foreign.isProblemJson()).isTrue();
        assertThat(foreign.code()).isEqualTo("not_found");
        assertThat(get("/api/v1/users/me/sessions", foreignAccess).json().size()).isEqualTo(1);

        // Una sessione inesistente risponde allo stesso modo.
        ApiResponse unknown = delete("/api/v1/users/me/sessions/" + UUID.randomUUID(), access);
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("not_found");

        // La propria sessione si revoca: resta solo quella corrente, l'altra non si rinnova più.
        String secondRefresh = second.json().get("refreshToken").asString();
        ApiResponse revoked = delete("/api/v1/users/me/sessions/" + secondId, access);
        assertThat(revoked.status()).isEqualTo(204);
        JsonNode remaining = get("/api/v1/users/me/sessions", access).json();
        assertThat(remaining.size()).isEqualTo(1);
        assertThat(sessionByAgent(remaining, "BrowserUno/1.0").get("current").asBoolean()).isTrue();
        ApiResponse refreshRevoked = refreshWith(secondRefresh);
        assertThat(refreshRevoked.status()).isEqualTo(401);
        assertThat(refreshRevoked.code()).isEqualTo("invalid_refresh_token");
    }

    @Test
    void revokeOtherSessionsKeepsOnlyTheCurrentOne() {
        createUser(EMAIL, UserRole.BUYER);
        ApiResponse first = loginWithAgent(EMAIL, "BrowserUno/1.0");
        ApiResponse second = loginWithAgent(EMAIL, "BrowserDue/2.0");
        loginWithAgent(EMAIL, "BrowserTre/3.0");
        String access = accessToken(first);
        String currentId = sessionByAgent(get("/api/v1/users/me/sessions", access).json(), "BrowserUno/1.0")
                .get("id").asString();

        ApiResponse revoked = delete("/api/v1/users/me/sessions/others", access);

        assertThat(revoked.status()).isEqualTo(204);
        JsonNode remaining = get("/api/v1/users/me/sessions", access).json();
        assertThat(remaining.size()).isEqualTo(1);
        assertThat(remaining.get(0).get("id").asString()).isEqualTo(currentId);
        assertThat(remaining.get(0).get("current").asBoolean()).isTrue();
        ApiResponse refreshRevoked = refreshWith(second.json().get("refreshToken").asString());
        assertThat(refreshRevoked.status()).isEqualTo(401);
        assertThat(refreshRevoked.code()).isEqualTo("invalid_refresh_token");
    }

    @Test
    void passwordChangeRevokesAllSessions() {
        createUser(EMAIL, UserRole.BUYER);
        ApiResponse first = loginWithAgent(EMAIL, "BrowserUno/1.0");
        ApiResponse second = loginWithAgent(EMAIL, "BrowserDue/2.0");
        String access = accessToken(first);
        assertThat(get("/api/v1/users/me/sessions", access).json().size()).isEqualTo(2);

        ApiResponse changed = put("/api/v1/users/me/password", body(Map.of(
                "currentPassword", DEFAULT_PASSWORD,
                "newPassword", "Nuova-Password-2026")), access);

        assertThat(changed.status()).isEqualTo(204);
        ApiResponse sessions = get("/api/v1/users/me/sessions", access);
        assertThat(sessions.status()).isEqualTo(200);
        assertThat(sessions.json().size()).isZero();
        ApiResponse refreshRevoked = refreshWith(second.json().get("refreshToken").asString());
        assertThat(refreshRevoked.status()).isEqualTo(401);
        assertThat(refreshRevoked.code()).isEqualTo("invalid_refresh_token");
    }
}
