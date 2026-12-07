package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

/**
 * Gestione utenti riservata agli ADMIN, più il cambio password self-service.
 *
 * <p>Verifica le specifiche approvate in M2: elenco paginato, creazione, modifica di ruoli e stato
 * attivo. Nessun reset password da admin, nessuna cancellazione, {@code password_hash} mai in
 * risposta.</p>
 */
class UserAdminApiTest extends AbstractApiIntegrationTest {

    private String adminToken() {
        createUser("admin@example.com", UserRole.ADMIN);
        return loginAndGetAccessToken("admin@example.com");
    }

    private String createUserBody(String email, String role) {
        return body(Map.of(
                "email", email,
                "fullName", "Utente " + email,
                "password", DEFAULT_PASSWORD,
                "roles", List.of(role)));
    }

    @Test
    void listIsPaginatedSortedAndFreeOfSecrets() {
        createUser("admin@example.com", UserRole.ADMIN);
        createUser("buyer1@example.com", UserRole.BUYER);
        createUser("buyer2@example.com", UserRole.BUYER);
        createUser("viewer@example.com", UserRole.VIEWER);
        String token = loginAndGetAccessToken("admin@example.com");

        ApiResponse firstPage = get("/api/v1/users?page=0&size=2&sort=email,asc", token);

        assertThat(firstPage.status()).isEqualTo(200);
        var json = firstPage.json();
        assertThat(json.get("page").asInt()).isZero();
        assertThat(json.get("size").asInt()).isEqualTo(2);
        assertThat(json.get("totalElements").asLong()).isEqualTo(4);
        assertThat(json.get("totalPages").asInt()).isEqualTo(2);
        assertThat(json.get("content").size()).isEqualTo(2);
        assertThat(json.get("content").get(0).get("email").asString()).isEqualTo("admin@example.com");
        assertThat(json.get("content").get(1).get("email").asString()).isEqualTo("buyer1@example.com");
        assertThat(firstPage.body()).doesNotContain("passwordHash", "$2a$", "$2b$");

        ApiResponse secondPage = get("/api/v1/users?page=1&size=2&sort=email,asc", token);
        assertThat(secondPage.json().get("content").get(0).get("email").asString())
                .isEqualTo("buyer2@example.com");
        assertThat(secondPage.json().get("content").get(1).get("email").asString())
                .isEqualTo("viewer@example.com");
    }

    @Test
    void createUserReturnsCreatedUserWithRoles() {
        String token = adminToken();

        ApiResponse response = post("/api/v1/users", body(Map.of(
                "email", "Nuovo.Utente@Example.com",
                "fullName", "Nuovo Utente",
                "password", DEFAULT_PASSWORD,
                "roles", List.of("BUYER", "VIEWER"))), token);

        assertThat(response.status()).isEqualTo(201);
        var json = response.json();
        assertThat(json.get("email").asString()).isEqualTo("nuovo.utente@example.com");
        assertThat(json.get("active").asBoolean()).isTrue();
        assertThat(json.get("roles").toString()).isEqualTo("[\"BUYER\",\"VIEWER\"]");
        assertThat(json.get("id").asString()).isNotBlank();
        assertThat(response.body()).doesNotContain("passwordHash");

        // L'utente creato può autenticarsi con la password iniziale.
        assertThat(login("nuovo.utente@example.com", DEFAULT_PASSWORD).status()).isEqualTo(200);
    }

    @Test
    void duplicateEmailIsRejectedCaseInsensitively() {
        createUser("buyer@example.com", UserRole.BUYER);
        String token = adminToken();

        ApiResponse response = post("/api/v1/users", createUserBody("BUYER@example.com", "BUYER"), token);

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("email_already_exists");
    }


    @Test
    void patchReplacesRolesAndDeactivatesTheUser() {
        AppUser buyer = createUser("buyer@example.com", UserRole.BUYER);
        String token = adminToken();

        ApiResponse rolesUpdated = patch("/api/v1/users/" + buyer.getId(),
                body(Map.of("roles", List.of("PROCUREMENT_MANAGER"))), token);
        assertThat(rolesUpdated.status()).isEqualTo(200);
        assertThat(rolesUpdated.json().get("roles").toString())
                .isEqualTo("[\"PROCUREMENT_MANAGER\"]");

        ApiResponse deactivated = patch("/api/v1/users/" + buyer.getId(),
                body(Map.of("active", false)), token);
        assertThat(deactivated.status()).isEqualTo(200);
        assertThat(deactivated.json().get("active").asBoolean()).isFalse();

        assertThat(login("buyer@example.com", DEFAULT_PASSWORD).status()).isEqualTo(401);
    }

    @Test
    void deactivationRevokesOpenSessions() {
        createUser("buyer@example.com", UserRole.BUYER);
        String refreshToken = login("buyer@example.com", DEFAULT_PASSWORD).json()
                .get("refreshToken").asString();
        String adminToken = adminToken();
        UUID buyerId = userRepository.findByEmailIgnoreCase("buyer@example.com").orElseThrow().getId();

        ApiResponse response = patch("/api/v1/users/" + buyerId, body(Map.of("active", false)), adminToken);

        assertThat(response.status()).isEqualTo(200);
        ApiResponse refresh = post("/api/v1/auth/refresh",
                body(Map.of("refreshToken", refreshToken)), null);
        assertThat(refresh.status()).isEqualTo(401);
        assertThat(refresh.code()).isEqualTo("invalid_refresh_token");
    }

    @Test
    void emptyPatchIsRejected() {
        AppUser buyer = createUser("buyer@example.com", UserRole.BUYER);
        String token = adminToken();

        ApiResponse response = patch("/api/v1/users/" + buyer.getId(), "{}", token);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("validation_failed");
    }

    @Test
    void unknownUserReturns404() {
        String token = adminToken();

        ApiResponse response = patch("/api/v1/users/" + UUID.randomUUID(),
                body(Map.of("active", false)), token);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.code()).isEqualTo("not_found");
    }

    @Test
    void invalidPaginationParametersAreRejected() {
        String token = adminToken();

        ApiResponse unknownSort = get("/api/v1/users?sort=passwordHash,asc", token);
        ApiResponse tooLarge = get("/api/v1/users?size=101", token);
        ApiResponse negativePage = get("/api/v1/users?page=-1", token);

        assertThat(unknownSort.status()).isEqualTo(400);
        assertThat(unknownSort.code()).isEqualTo("validation_failed");
        assertThat(tooLarge.status()).isEqualTo(400);
        assertThat(negativePage.status()).isEqualTo(400);
    }

    @Test
    void weakInitialPasswordIsRejected() {
        String token = adminToken();

        ApiResponse response = post("/api/v1/users", body(Map.of(
                "email", "buyer@example.com",
                "fullName", "Buyer",
                "password", "corta",
                "roles", List.of("BUYER"))), token);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("validation_failed");
        assertThat(response.json().get("errors").get(0).get("field").asString()).isEqualTo("password");
    }
}
