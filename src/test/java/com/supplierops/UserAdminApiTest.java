package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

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

    /** {@code q} cerca su email e nome, senza distinzione di maiuscole; senza {@code q} l'elenco è completo. */
    @Test
    void listFiltersByEmailAndNameWithoutCaseSensitivity() {
        String token = adminToken();
        createNamedUser(token, "mario.rossi@example.com", "Mario Rossi", "BUYER");
        createNamedUser(token, "lucia.bianchi@example.com", "Lucia Bianchi", "VIEWER");
        createNamedUser(token, "anna.verdi@example.com", "Anna Verdi", "BUYER");

        assertThat(emails(get("/api/v1/users?q=ROSSI", token).json()))
                .containsExactly("mario.rossi@example.com");
        assertThat(emails(get("/api/v1/users?q=bianchi", token).json()))
                .containsExactly("lucia.bianchi@example.com");
        assertThat(emails(get("/api/v1/users?q=ANNA.VERDI", token).json()))
                .containsExactly("anna.verdi@example.com");
        assertThat(get("/api/v1/users?q=example.com", token).json().get("totalElements").asLong())
                .isEqualTo(4);
        assertThat(get("/api/v1/users?q=nessuno", token).json().get("totalElements").asLong()).isZero();
        // Un termine di soli spazi non restringe l'elenco, come nelle altre liste.
        assertThat(get("/api/v1/users?q=%20%20", token).json().get("totalElements").asLong())
                .isEqualTo(4);
    }

    /** I caratteri jolly restano testo; il filtro convive con paginazione e ordinamento. */
    @Test
    void listFilterTreatsWildcardsAsTextAndWorksWithPaginationAndSort() {
        String token = adminToken();
        createNamedUser(token, "alfa@example.com", "Sconto 50% Srl", "VIEWER");
        createNamedUser(token, "beta@example.com", "Sconto 500 Srl", "VIEWER");
        createNamedUser(token, "gamma@example.com", "A_B Utente", "VIEWER");
        createNamedUser(token, "delta@example.com", "AXB Utente", "VIEWER");

        assertThat(emails(get("/api/v1/users?q=50%25", token).json()))
                .containsExactly("alfa@example.com");
        assertThat(emails(get("/api/v1/users?q=a_b", token).json()))
                .containsExactly("gamma@example.com");

        // «utente» compare nel nome degli ultimi due e nel nome dell'admin di default: tre utenti.
        ApiResponse firstPage = get("/api/v1/users?q=utente&page=0&size=2&sort=email,desc", token);
        ApiResponse secondPage = get("/api/v1/users?q=utente&page=1&size=2&sort=email,desc", token);

        assertThat(firstPage.status()).isEqualTo(200);
        assertThat(firstPage.json().get("totalElements").asLong()).isEqualTo(3);
        assertThat(firstPage.json().get("totalPages").asInt()).isEqualTo(2);
        assertThat(emails(firstPage.json()))
                .containsExactly("gamma@example.com", "delta@example.com");
        assertThat(emails(secondPage.json())).containsExactly("admin@example.com");
    }

    /** Il filtro non cambia i permessi: l'elenco utenti resta degli amministratori. */
    @Test
    void userFilterIsReservedToAdmins() {
        String buyerToken = loginAs("buyer@example.com", UserRole.BUYER);

        ApiResponse response = get("/api/v1/users?q=buyer@example.com", buyerToken);

        assertThat(response.status()).isEqualTo(403);
        assertThat(response.code()).isEqualTo("access_denied");
    }

    private void createNamedUser(String token, String email, String fullName, String role) {
        ApiResponse response = post("/api/v1/users", body(Map.of(
                "email", email,
                "fullName", fullName,
                "password", DEFAULT_PASSWORD,
                "roles", List.of(role))), token);
        assertThat(response.status())
                .as("creazione utente %s non riuscita: %s", email, response.body())
                .isEqualTo(201);
    }

    private static List<String> emails(JsonNode page) {
        List<String> emails = new ArrayList<>();
        JsonNode content = page.get("content");
        for (int index = 0; index < content.size(); index++) {
            emails.add(content.get(index).get("email").asString());
        }
        return emails;
    }
}
