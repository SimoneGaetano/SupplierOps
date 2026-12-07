package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.supplierops.common.security.RefreshTokenGenerator;
import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

/**
 * Flusso di autenticazione completo su PostgreSQL reale e HTTP reale:
 * login, refresh con rotazione, reuse detection, logout, cambio password, utente corrente.
 */
class AuthFlowApiTest extends AbstractApiIntegrationTest {

    @Autowired
    private RefreshTokenGenerator tokenGenerator;

    @Test
    void loginReturnsBearerTokenPair() {
        createUser("buyer@example.com", UserRole.BUYER);

        ApiResponse response = login("BUYER@example.com", DEFAULT_PASSWORD);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.contentType()).startsWith("application/json");
        var json = response.json();
        assertThat(json.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(json.get("accessToken").asString()).isNotBlank();
        assertThat(json.get("refreshToken").asString()).isNotBlank();
        assertThat(json.get("expiresIn").asLong()).isBetween(880L, 900L);
        assertThat(json.get("refreshTokenExpiresIn").asLong()).isBetween(604_000L, 604_800L);
    }

    @Test
    void loginFailuresAreIndistinguishable() {
        createUser("active@example.com", UserRole.BUYER);
        createUser("disabled@example.com", false, UserRole.BUYER);

        ApiResponse wrongPassword = login("active@example.com", "password-sbagliata");
        ApiResponse unknownEmail = login("unknown@example.com", "password-sbagliata");
        ApiResponse disabledUser = login("disabled@example.com", DEFAULT_PASSWORD);

        for (ApiResponse response : List.of(wrongPassword, unknownEmail, disabledUser)) {
            assertThat(response.status()).isEqualTo(401);
            assertThat(response.isProblemJson()).isTrue();
            assertThat(response.code()).isEqualTo("invalid_credentials");
        }
        // Stesso percorso, stesso detail: nessuna differenza osservabile tra i tre casi.
        assertThat(unknownEmail.body()).isEqualTo(wrongPassword.body());
        assertThat(disabledUser.body()).isEqualTo(wrongPassword.body());
    }

    @Test
    void refreshRotatesTokenAndReuseRevokesTheWholeFamily() {
        createUser("buyer@example.com", UserRole.BUYER);
        var login = login("buyer@example.com", DEFAULT_PASSWORD).json();
        String firstRefreshToken = login.get("refreshToken").asString();

        ApiResponse rotation = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", firstRefreshToken)), null);

        assertThat(rotation.status()).isEqualTo(200);
        String secondRefreshToken = rotation.json().get("refreshToken").asString();
        assertThat(secondRefreshToken).isNotEqualTo(firstRefreshToken);
        String newAccessToken = rotation.json().get("accessToken").asString();
        assertThat(get("/api/v1/auth/me", newAccessToken).status()).isEqualTo(200);

        // Il token già ruotato è revocato: presentarlo di nuovo è reuse detection.
        ApiResponse reuse = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", firstRefreshToken)), null);
        assertThat(reuse.status()).isEqualTo(401);
        assertThat(reuse.code()).isEqualTo("invalid_refresh_token");

        // Anche il token "buono" appena emesso appartiene alla famiglia revocata.
        ApiResponse afterReuse = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", secondRefreshToken)), null);
        assertThat(afterReuse.status()).isEqualTo(401);
        assertThat(afterReuse.code()).isEqualTo("invalid_refresh_token");

        assertThat(revokedReasonOf(secondRefreshToken)).isEqualTo("REUSE_DETECTED");
        assertThat(countTokensRevokedWithoutReason()).isZero();
    }

    @Test
    void logoutRevokesTheFamily() {
        createUser("buyer@example.com", UserRole.BUYER);
        String refreshToken = login("buyer@example.com", DEFAULT_PASSWORD).json()
                .get("refreshToken").asString();

        ApiResponse logout = post("/api/v1/auth/logout",
                body(Map.of("refreshToken", refreshToken)), null);

        assertThat(logout.status()).isEqualTo(204);
        assertThat(logout.body()).isEmpty();
        ApiResponse refresh = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", refreshToken)), null);
        assertThat(refresh.status()).isEqualTo(401);
        assertThat(refresh.code()).isEqualTo("invalid_refresh_token");
        assertThat(revokedReasonOf(refreshToken)).isEqualTo("LOGOUT");
    }

    @Test
    void logoutWithUnknownTokenIsIdempotent() {
        ApiResponse logout = post("/api/v1/auth/logout",
                body(Map.of("refreshToken", "token-che-non-esiste")), null);
        assertThat(logout.status()).isEqualTo(204);
    }

    @Test
    void passwordChangeRequiresCurrentPasswordAndRevokesAllSessions() {
        String newPassword = "nuova-password-lunga-1";
        createUser("buyer@example.com", UserRole.BUYER);
        var login = login("buyer@example.com", DEFAULT_PASSWORD).json();
        String accessToken = login.get("accessToken").asString();
        String firstRefreshToken = login.get("refreshToken").asString();

        ApiResponse wrongCurrent = put("/api/v1/users/me/password",
                body(Map.of("currentPassword", "password-sbagliata", "newPassword", newPassword)), accessToken);
        assertThat(wrongCurrent.status()).isEqualTo(400);
        assertThat(wrongCurrent.code()).isEqualTo("invalid_current_password");

        // Una password attuale errata non revoca nulla: il refresh funziona ancora.
        ApiResponse rotation = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", firstRefreshToken)), null);
        assertThat(rotation.status()).isEqualTo(200);
        String secondRefreshToken = rotation.json().get("refreshToken").asString();

        ApiResponse changed = put("/api/v1/users/me/password",
                body(Map.of("currentPassword", DEFAULT_PASSWORD, "newPassword", newPassword)), accessToken);
        assertThat(changed.status()).isEqualTo(204);

        ApiResponse refreshAfterChange = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", secondRefreshToken)), null);
        assertThat(refreshAfterChange.status()).isEqualTo(401);
        assertThat(refreshAfterChange.code()).isEqualTo("invalid_refresh_token");

        assertThat(login("buyer@example.com", DEFAULT_PASSWORD).status()).isEqualTo(401);
        assertThat(login("buyer@example.com", newPassword).status()).isEqualTo(200);
    }

    @Test
    void deactivatedUserCannotLoginNorRefresh() {
        AppUser user = createUser("buyer@example.com", UserRole.BUYER);
        String refreshToken = login("buyer@example.com", DEFAULT_PASSWORD).json()
                .get("refreshToken").asString();

        user.setActive(false);
        userRepository.save(user);

        ApiResponse login = login("buyer@example.com", DEFAULT_PASSWORD);
        assertThat(login.status()).isEqualTo(401);
        assertThat(login.code()).isEqualTo("invalid_credentials");

        ApiResponse refresh = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", refreshToken)), null);
        assertThat(refresh.status()).isEqualTo(401);
        assertThat(refresh.code()).isEqualTo("invalid_refresh_token");
        // La rotazione avviene prima del controllo sull'utente: la famiglia resta comunque
        // completamente revocata, quindi nessun token della sessione è riutilizzabile.
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from refresh_token where revoked_at is null", Long.class)).isZero();
    }

    @Test
    void meReturnsTheCurrentUserWithoutSecrets() {
        AppUser user = createUser("buyer@example.com", UserRole.BUYER, UserRole.VIEWER);
        String accessToken = loginAndGetAccessToken("buyer@example.com");

        ApiResponse response = get("/api/v1/auth/me", accessToken);

        assertThat(response.status()).isEqualTo(200);
        var json = response.json();
        assertThat(json.get("id").asString()).isEqualTo(user.getId().toString());
        assertThat(json.get("email").asString()).isEqualTo("buyer@example.com");
        assertThat(json.get("active").asBoolean()).isTrue();
        var roleNodes = json.get("roles");
        assertThat(roleNodes.isArray()).isTrue();
        var roleNames = new java.util.ArrayList<String>();
        roleNodes.forEach(role -> roleNames.add(role.asString()));
        assertThat(roleNames).containsExactly("BUYER", "VIEWER");
        assertThat(json.has("passwordHash")).isFalse();
        assertThat(response.body()).doesNotContain("passwordHash", "$2a$", "$2b$");
    }

    @Test
    void refreshWithUnknownTokenReturns401() {
        ApiResponse response = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", "token-inventato")), null);
        assertThat(response.status()).isEqualTo(401);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("invalid_refresh_token");
    }

    private String revokedReasonOf(String rawToken) {
        return jdbcTemplate.queryForObject(
                "select revoked_reason from refresh_token where token_hash = ?",
                String.class, tokenGenerator.hash(rawToken));
    }

    private long countTokensRevokedWithoutReason() {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from refresh_token where revoked_at is not null and revoked_reason is null",
                Long.class);
        return count == null ? 0 : count;
    }
}
