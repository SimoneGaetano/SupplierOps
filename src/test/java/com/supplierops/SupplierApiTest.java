package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * API dei fornitori: creazione, normalizzazione della partita IVA, disattivazione senza
 * cancellazione, ricerca, validazione e autorizzazione.
 *
 * <p>I test usano HTTP reale, quindi attraversano i filtri di sicurezza e la validazione come un
 * client vero.</p>
 */
class SupplierApiTest extends AbstractApiIntegrationTest {

    private String buyerToken() {
        return loginAs("buyer@example.com", UserRole.BUYER);
    }

    private String supplierBody(String name, String vatNumber) {
        return body(Map.of("name", name, "vatNumber", vatNumber, "countryCode", "IT"));
    }

    private String createSupplier(String token, String name, String vatNumber) {
        ApiResponse response = post("/api/v1/suppliers", supplierBody(name, vatNumber), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione fornitore fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    private List<String> names(JsonNode page) {
        List<String> names = new ArrayList<>();
        JsonNode content = page.get("content");
        for (int i = 0; i < content.size(); i++) {
            names.add(content.get(i).get("name").asString());
        }
        return names;
    }

    private List<String> errorFields(ApiResponse response) {
        List<String> fields = new ArrayList<>();
        JsonNode errors = response.json().get("errors");
        for (int i = 0; i < errors.size(); i++) {
            fields.add(errors.get(i).get("field").asString());
        }
        return fields;
    }

    @Test
    void createReturns201WithLocationAndStoresNormalizedVatNumber() {
        String token = buyerToken();

        ApiResponse response = post("/api/v1/suppliers", body(Map.of(
                "name", "  Acme S.p.A.  ",
                "vatNumber", "it 123 456 78901",
                "email", "acquisti@acme.example",
                "city", "Milano",
                "countryCode", "it")), token);

        assertThat(response.status()).isEqualTo(201);
        JsonNode json = response.json();
        assertThat(json.get("name").asString()).isEqualTo("Acme S.p.A.");
        assertThat(json.get("vatNumber").asString()).isEqualTo("IT12345678901");
        assertThat(json.get("countryCode").asString()).isEqualTo("IT");
        assertThat(json.get("active").asBoolean()).isTrue();
        assertThat(json.get("id").asString()).isNotBlank();
        assertThat(response.header("Location"))
                .endsWith("/api/v1/suppliers/" + json.get("id").asString());

        // Audit: created_by è l'utente del token, le date le valorizza il listener JPA.
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select created_by, created_at, updated_at from supplier where vat_number = ?",
                "IT12345678901");
        UUID buyerId = userRepository.findByEmailIgnoreCase("buyer@example.com").orElseThrow().getId();
        assertThat(row.get("created_by")).isEqualTo(buyerId);
        assertThat(row.get("created_at")).isNotNull();
        assertThat(row.get("updated_at")).isNotNull();
    }

    @Test
    void duplicateVatNumberIsRejectedEvenWithDifferentSpacingAndCase() {
        String token = buyerToken();
        createSupplier(token, "Acme S.p.A.", "IT12345678901");

        ApiResponse duplicate = post("/api/v1/suppliers",
                supplierBody("Acme Duplicata", "It 123 456 78901"), token);

        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.isProblemJson()).isTrue();
        assertThat(duplicate.code()).isEqualTo("supplier_vat_already_exists");
    }

    @Test
    void deactivationKeepsTheSupplierReadableAndReactivationIsPossible() {
        String token = buyerToken();
        String acmeId = createSupplier(token, "Acme", "IT11111111111");
        createSupplier(token, "Beta", "IT22222222222");

        ApiResponse deactivated = patch("/api/v1/suppliers/" + acmeId,
                body(Map.of("active", false)), token);
        assertThat(deactivated.status()).isEqualTo(200);
        assertThat(deactivated.json().get("active").asBoolean()).isFalse();

        // Il fornitore disattivato resta leggibile: serve a interpretare lo storico.
        ApiResponse detail = get("/api/v1/suppliers/" + acmeId, token);
        assertThat(detail.status()).isEqualTo(200);
        assertThat(detail.json().get("active").asBoolean()).isFalse();

        assertThat(names(get("/api/v1/suppliers", token).json())).containsExactly("Acme", "Beta");
        assertThat(names(get("/api/v1/suppliers?active=true", token).json())).containsExactly("Beta");
        assertThat(names(get("/api/v1/suppliers?active=false", token).json())).containsExactly("Acme");

        ApiResponse reactivated = patch("/api/v1/suppliers/" + acmeId,
                body(Map.of("active", true)), token);
        assertThat(reactivated.status()).isEqualTo(200);
        assertThat(reactivated.json().get("active").asBoolean()).isTrue();
        assertThat(names(get("/api/v1/suppliers?active=false", token).json())).isEmpty();
    }

    @Test
    void supplierCannotBeDeleted() {
        String token = buyerToken();
        String id = createSupplier(token, "Acme", "IT11111111111");

        ApiResponse response = delete("/api/v1/suppliers/" + id, token);

        assertThat(response.status()).isEqualTo(405);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("method_not_allowed");
        assertThat(get("/api/v1/suppliers/" + id, token).status()).isEqualTo(200);
    }

    @Test
    void patchCanCorrectTheVatNumberButNotDuplicateIt() {
        String token = buyerToken();
        String acmeId = createSupplier(token, "Acme", "IT11111111111");
        createSupplier(token, "Beta", "IT22222222222");

        ApiResponse updated = patch("/api/v1/suppliers/" + acmeId,
                body(Map.of("vatNumber", "it 333 333 33333")), token);
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.json().get("vatNumber").asString()).isEqualTo("IT33333333333");

        ApiResponse conflict = patch("/api/v1/suppliers/" + acmeId,
                body(Map.of("vatNumber", "IT 222 222 22222")), token);
        assertThat(conflict.status()).isEqualTo(409);
        assertThat(conflict.code()).isEqualTo("supplier_vat_already_exists");
    }

    @Test
    void validationErrorsListEveryInvalidField() {
        String token = buyerToken();

        ApiResponse response = post("/api/v1/suppliers", body(Map.of(
                "name", " ",
                "vatNumber", "IT-123",
                "email", "non-una-email",
                "countryCode", "ITA")), token);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("validation_failed");
        assertThat(errorFields(response)).contains("name", "vatNumber", "email", "countryCode");
    }

    @Test
    void emptyPatchAndInvalidQueryParametersAreRejected() {
        String token = buyerToken();
        String id = createSupplier(token, "Acme", "IT11111111111");

        ApiResponse emptyPatch = patch("/api/v1/suppliers/" + id, "{}", token);
        ApiResponse badFilter = get("/api/v1/suppliers?active=forse", token);

        assertThat(emptyPatch.status()).isEqualTo(400);
        assertThat(emptyPatch.code()).isEqualTo("validation_failed");
        assertThat(badFilter.status()).isEqualTo(400);
        assertThat(errorFields(badFilter)).contains("active");
    }

    @Test
    void listSupportsSearchPaginationSortingAndWhitelist() {
        String token = buyerToken();
        createSupplier(token, "Alfa Srl", "IT11111111111");
        createSupplier(token, "Beta Srl", "IT22222222222");
        createSupplier(token, "Gamma Spa", "IT33333333333");

        JsonNode page = get("/api/v1/suppliers?page=0&size=2&sort=name,desc", token).json();
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("size").asInt()).isEqualTo(2);
        assertThat(page.get("totalElements").asLong()).isEqualTo(3);
        assertThat(page.get("totalPages").asInt()).isEqualTo(2);
        assertThat(names(page)).containsExactly("Gamma Spa", "Beta Srl");

        // Ricerca case-insensitive su nome e su partita IVA.
        assertThat(names(get("/api/v1/suppliers?q=BET", token).json())).containsExactly("Beta Srl");
        assertThat(names(get("/api/v1/suppliers?q=it333", token).json())).containsExactly("Gamma Spa");

        assertThat(get("/api/v1/suppliers?sort=vatNumber,asc", token).status()).isEqualTo(200);
        ApiResponse unknownSort = get("/api/v1/suppliers?sort=createdBy,asc", token);
        ApiResponse tooLarge = get("/api/v1/suppliers?size=101", token);
        assertThat(unknownSort.status()).isEqualTo(400);
        assertThat(unknownSort.code()).isEqualTo("validation_failed");
        assertThat(tooLarge.status()).isEqualTo(400);
    }

    @Test
    void everyAuthenticatedRoleCanReadSuppliers() {
        String writerToken = loginAs("pm@example.com", UserRole.PROCUREMENT_MANAGER);
        String id = createSupplier(writerToken, "Acme", "IT11111111111");

        for (UserRole role : UserRole.values()) {
            String token = loginAs("lettore-" + role.name().toLowerCase(java.util.Locale.ROOT) + "@example.com",
                    role);
            assertThat(get("/api/v1/suppliers", token).status()).isEqualTo(200);
            assertThat(get("/api/v1/suppliers/" + id, token).status()).isEqualTo(200);
        }
    }

    @Test
    void writeRequiresProcurementManagerOrBuyer() {
        String viewerToken = loginAs("viewer@example.com", UserRole.VIEWER);
        String adminToken = loginAs("admin@example.com", UserRole.ADMIN);
        String payload = supplierBody("Acme", "IT11111111111");

        ApiResponse viewerCreate = post("/api/v1/suppliers", payload, viewerToken);
        ApiResponse adminCreate = post("/api/v1/suppliers", payload, adminToken);
        ApiResponse adminPatch = patch("/api/v1/suppliers/" + UUID.randomUUID(),
                body(Map.of("active", false)), adminToken);
        ApiResponse viewerDelete = delete("/api/v1/suppliers/" + UUID.randomUUID()
                + "/contacts/" + UUID.randomUUID(), viewerToken);

        assertThat(viewerCreate.status()).isEqualTo(403);
        assertThat(viewerCreate.code()).isEqualTo("access_denied");
        assertThat(adminCreate.status()).isEqualTo(403);
        assertThat(adminPatch.status()).isEqualTo(403);
        assertThat(viewerDelete.status()).isEqualTo(403);
    }

    @Test
    void anonymousRequestsGet401ProblemJson() {
        ApiResponse read = get("/api/v1/suppliers", null);
        ApiResponse create = post("/api/v1/suppliers", supplierBody("Acme", "IT11111111111"), null);

        assertThat(read.status()).isEqualTo(401);
        assertThat(read.isProblemJson()).isTrue();
        assertThat(read.code()).isEqualTo("unauthorized");
        assertThat(create.status()).isEqualTo(401);
    }

    @Test
    void unknownSupplierReturns404() {
        String token = buyerToken();
        UUID missing = UUID.randomUUID();

        assertThat(get("/api/v1/suppliers/" + missing, token).code()).isEqualTo("not_found");
        ApiResponse patch = patch("/api/v1/suppliers/" + missing, body(Map.of("active", false)), token);
        assertThat(patch.status()).isEqualTo(404);
        assertThat(patch.code()).isEqualTo("not_found");
    }
}
