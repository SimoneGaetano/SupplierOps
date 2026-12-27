package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

/**
 * Area personale dell'utente autenticato: modifica del nome e preferenze persistite.
 *
 * <p>Verifica che il profilo tocchi solo {@code fullName} (email, ruoli e stato attivo non sono
 * modificabili dall'utente, anche se il client prova a mandarli), i default delle preferenze senza
 * riga in tabella, l'upsert parziale e la validazione dei valori ammessi.</p>
 */
class UserAccountApiTest extends AbstractApiIntegrationTest {

    private static final String EMAIL = "account-buyer@example.com";

    private String buyerToken() {
        createUser(EMAIL, UserRole.BUYER);
        return loginAndGetAccessToken(EMAIL);
    }

    private int preferencesRows(AppUser user) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from user_preferences where user_id = ?", Integer.class, user.getId());
        return count == null ? 0 : count;
    }

    @Test
    void patchProfileUpdatesOnlyTheNameTrimmed() {
        AppUser buyer = createUser(EMAIL, UserRole.BUYER);
        String token = loginAndGetAccessToken(EMAIL);

        ApiResponse response = patch("/api/v1/users/me", body(Map.of("fullName", "  Mario Rossi  ")), token);

        assertThat(response.status()).as("corpo: %s", response.body()).isEqualTo(200);
        assertThat(response.json().get("fullName").asString()).isEqualTo("Mario Rossi");
        assertThat(response.json().get("email").asString()).isEqualTo(EMAIL);
        assertThat(response.json().get("roles").toString()).isEqualTo("[\"BUYER\"]");
        assertThat(response.json().get("active").asBoolean()).isTrue();
        assertThat(response.body()).doesNotContain("passwordHash");
        assertThat(userRepository.findById(buyer.getId()).orElseThrow().getFullName()).isEqualTo("Mario Rossi");
    }

    @Test
    void patchProfileIgnoresEmailRolesAndActiveSentByTheClient() {
        AppUser buyer = createUser(EMAIL, UserRole.BUYER);
        String token = loginAndGetAccessToken(EMAIL);

        ApiResponse response = patch("/api/v1/users/me", body(Map.of(
                "fullName", "Nome Nuovo",
                "email", "altro@example.com",
                "roles", List.of("ADMIN"),
                "active", false)), token);

        assertThat(response.status()).as("corpo: %s", response.body()).isEqualTo(200);
        AppUser stored = userRepository.findById(buyer.getId()).orElseThrow();
        assertThat(stored.getFullName()).isEqualTo("Nome Nuovo");
        assertThat(stored.getEmail()).isEqualTo(EMAIL);
        assertThat(stored.getRoles()).containsExactly(UserRole.BUYER);
        assertThat(stored.isActive()).isTrue();
    }

    @Test
    void patchProfileRejectsBlankAndTooLongNames() {
        createUser(EMAIL, UserRole.BUYER);
        String token = loginAndGetAccessToken(EMAIL);

        ApiResponse blank = patch("/api/v1/users/me", body(Map.of("fullName", "   ")), token);
        assertThat(blank.status()).isEqualTo(400);
        assertThat(blank.isProblemJson()).isTrue();
        assertThat(blank.code()).isEqualTo("validation_failed");
        assertThat(blank.json().get("errors").get(0).get("field").asString()).isEqualTo("fullName");

        ApiResponse tooLong = patch("/api/v1/users/me", body(Map.of("fullName", "a".repeat(151))), token);
        assertThat(tooLong.status()).isEqualTo(400);
        assertThat(tooLong.code()).isEqualTo("validation_failed");
    }

    @Test
    void preferencesStartFromDefaultsWithoutARowAndSaveOnFirstPatch() {
        AppUser buyer = createUser(EMAIL, UserRole.BUYER);
        String token = loginAndGetAccessToken(EMAIL);

        ApiResponse defaults = get("/api/v1/users/me/preferences", token);

        assertThat(defaults.status()).isEqualTo(200);
        assertThat(defaults.json().get("theme").asString()).isEqualTo("SYSTEM");
        assertThat(defaults.json().get("sidebarCollapsed").asBoolean()).isFalse();
        assertThat(defaults.json().get("defaultPageSize").asInt()).isEqualTo(10);
        assertThat(preferencesRows(buyer)).isZero();

        ApiResponse saved = patch("/api/v1/users/me/preferences", body(Map.of("theme", "DARK")), token);

        assertThat(saved.status()).isEqualTo(200);
        assertThat(saved.json().get("theme").asString()).isEqualTo("DARK");
        assertThat(saved.json().get("sidebarCollapsed").asBoolean()).isFalse();
        assertThat(saved.json().get("defaultPageSize").asInt()).isEqualTo(10);
        assertThat(preferencesRows(buyer)).isEqualTo(1);
    }

    @Test
    void preferencesPatchIsPartialAndUpsertsTheSameRow() {
        AppUser buyer = createUser(EMAIL, UserRole.BUYER);
        String token = loginAndGetAccessToken(EMAIL);

        patch("/api/v1/users/me/preferences", body(Map.of("theme", "DARK")), token);
        ApiResponse second = patch("/api/v1/users/me/preferences",
                body(Map.of("sidebarCollapsed", true, "defaultPageSize", 50)), token);

        assertThat(second.status()).isEqualTo(200);
        assertThat(second.json().get("theme").asString()).isEqualTo("DARK");
        assertThat(second.json().get("sidebarCollapsed").asBoolean()).isTrue();
        assertThat(second.json().get("defaultPageSize").asInt()).isEqualTo(50);

        ApiResponse read = get("/api/v1/users/me/preferences", token);
        assertThat(read.json().get("theme").asString()).isEqualTo("DARK");
        assertThat(read.json().get("sidebarCollapsed").asBoolean()).isTrue();
        assertThat(read.json().get("defaultPageSize").asInt()).isEqualTo(50);
        assertThat(preferencesRows(buyer)).isEqualTo(1);
    }

    @Test
    void preferencesRejectValuesOutsideTheAllowedSets() {
        String token = buyerToken();

        ApiResponse badTheme = patch("/api/v1/users/me/preferences", body(Map.of("theme", "BLUE")), token);
        assertThat(badTheme.status()).isEqualTo(400);
        assertThat(badTheme.code()).isEqualTo("validation_failed");
        assertThat(badTheme.json().get("errors").get(0).get("field").asString()).isEqualTo("theme");

        ApiResponse badSize = patch("/api/v1/users/me/preferences", body(Map.of("defaultPageSize", 15)), token);
        assertThat(badSize.status()).isEqualTo(400);
        assertThat(badSize.code()).isEqualTo("validation_failed");
        assertThat(badSize.json().get("errors").get(0).get("field").asString()).isEqualTo("defaultPageSize");

        ApiResponse unchanged = get("/api/v1/users/me/preferences", token);
        assertThat(unchanged.json().get("theme").asString()).isEqualTo("SYSTEM");
        assertThat(unchanged.json().get("defaultPageSize").asInt()).isEqualTo(10);
    }

    @Test
    void preferencesAreStoredPerUser() {
        createUser(EMAIL, UserRole.BUYER);
        createUser("altro-buyer@example.com", UserRole.BUYER);
        String first = loginAndGetAccessToken(EMAIL);
        String second = loginAndGetAccessToken("altro-buyer@example.com");

        patch("/api/v1/users/me/preferences",
                body(Map.of("theme", "LIGHT", "sidebarCollapsed", true, "defaultPageSize", 10)), first);

        ApiResponse other = get("/api/v1/users/me/preferences", second);
        assertThat(other.json().get("theme").asString()).isEqualTo("SYSTEM");
        assertThat(other.json().get("sidebarCollapsed").asBoolean()).isFalse();
        assertThat(other.json().get("defaultPageSize").asInt()).isEqualTo(10);
    }
}
