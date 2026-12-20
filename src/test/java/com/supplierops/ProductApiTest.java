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
 * API del catalogo prodotti: SKU unico, unità di misura da un insieme chiuso, filtri, disattivazione
 * senza cancellazione e autorizzazione.
 */
class ProductApiTest extends AbstractApiIntegrationTest {

    private String buyerToken() {
        return loginAs("buyer@example.com", UserRole.BUYER);
    }

    private String productBody(String sku, String name, String unitOfMeasure) {
        return body(Map.of("sku", sku, "name", name, "unitOfMeasure", unitOfMeasure));
    }

    private String createProduct(String token, String sku, String name, String unitOfMeasure) {
        ApiResponse response = post("/api/v1/products", productBody(sku, name, unitOfMeasure), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione prodotto fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    private List<String> skus(JsonNode page) {
        List<String> skus = new ArrayList<>();
        JsonNode content = page.get("content");
        for (int i = 0; i < content.size(); i++) {
            skus.add(content.get(i).get("sku").asString());
        }
        return skus;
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
    void createReturns201WithLocationAndCanonicalUnitOfMeasure() {
        String token = buyerToken();

        ApiResponse response = post("/api/v1/products", body(Map.of(
                "sku", "  SKU-001  ",
                "name", "Viti M6",
                "description", "Viti a brugola in acciaio",
                "unitOfMeasure", "piece")), token);

        assertThat(response.status()).isEqualTo(201);
        JsonNode json = response.json();
        assertThat(json.get("sku").asString()).isEqualTo("SKU-001");
        assertThat(json.get("unitOfMeasure").asString()).isEqualTo("PIECE");
        assertThat(json.get("active").asBoolean()).isTrue();
        assertThat(response.header("Location"))
                .endsWith("/api/v1/products/" + json.get("id").asString());
    }

    @Test
    void duplicateSkuIsRejected() {
        String token = buyerToken();
        createProduct(token, "SKU-001", "Viti M6", "PIECE");

        ApiResponse duplicate = post("/api/v1/products",
                productBody("SKU-001", "Viti M8", "PIECE"), token);

        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.isProblemJson()).isTrue();
        assertThat(duplicate.code()).isEqualTo("product_sku_already_exists");
    }

    /**
     * Lo SKU si salva con gli spazi esterni rimossi e in maiuscolo, in creazione e in modifica;
     * l'unicità e la ricerca non dipendono da come è stato digitato.
     */
    @Test
    void skuIsTrimmedAndStoredInUpperCase() {
        String token = buyerToken();

        ApiResponse created = post("/api/v1/products",
                productBody(" ab-123 ", "Rondella M8", "PIECE"), token);

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.json().get("sku").asString()).isEqualTo("AB-123");

        // Lo stesso SKU digitato in minuscolo è un duplicato: il confronto ignora le maiuscole.
        ApiResponse duplicate = post("/api/v1/products",
                productBody("ab-123", "Rondella M10", "PIECE"), token);
        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.code()).isEqualTo("product_sku_already_exists");

        // La ricerca resta insensibile alle maiuscole: lista prodotti e ricerca globale.
        assertThat(skus(get("/api/v1/products?q=ab", token).json())).containsExactly("AB-123");
        assertThat(get("/api/v1/search?q=ab", token).json()
                .get("products").get("items").get(0).get("detail").asString()).isEqualTo("AB-123");

        // Anche la modifica normalizza il valore prima di salvarlo.
        String id = created.json().get("id").asString();
        ApiResponse renamed = patch("/api/v1/products/" + id,
                body(Map.of("sku", " ab-200 ")), token);
        assertThat(renamed.status()).isEqualTo(200);
        assertThat(renamed.json().get("sku").asString()).isEqualTo("AB-200");
    }

    @Test
    void invalidUnitOfMeasureIsAFieldValidationError() {
        String token = buyerToken();

        ApiResponse response = post("/api/v1/products",
                productBody("SKU-002", "Nastro", "LITRO"), token);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("validation_failed");
        assertThat(errorFields(response)).contains("unitOfMeasure");
    }

    @Test
    void descriptionOverTheLimitIsRejected() {
        String token = buyerToken();

        ApiResponse response = post("/api/v1/products", body(Map.of(
                "sku", "SKU-003",
                "name", "Tubo",
                "description", "x".repeat(1001),
                "unitOfMeasure", "METRE")), token);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("validation_failed");
        assertThat(errorFields(response)).contains("description");
    }

    @Test
    void listSupportsFiltersSearchAndWhitelist() {
        String token = buyerToken();
        createProduct(token, "SKU-001", "Viti M6", "PIECE");
        createProduct(token, "SKU-002", "Viti M8", "PIECE");
        createProduct(token, "SKU-003", "Nastro isolante", "METRE");

        // Ordinamento di default per SKU.
        assertThat(skus(get("/api/v1/products", token).json()))
                .containsExactly("SKU-001", "SKU-002", "SKU-003");
        assertThat(skus(get("/api/v1/products?sort=name,asc&size=2", token).json()))
                .containsExactly("SKU-003", "SKU-001");
        assertThat(skus(get("/api/v1/products?q=viti", token).json()))
                .containsExactly("SKU-001", "SKU-002");
        assertThat(skus(get("/api/v1/products?q=sku-003", token).json())).containsExactly("SKU-003");
        assertThat(skus(get("/api/v1/products?unitOfMeasure=METRE", token).json()))
                .containsExactly("SKU-003");
        assertThat(skus(get("/api/v1/products?active=true", token).json())).hasSize(3);

        ApiResponse unknownSort = get("/api/v1/products?sort=description,asc", token);
        ApiResponse tooLarge = get("/api/v1/products?size=101", token);
        ApiResponse badUnit = get("/api/v1/products?unitOfMeasure=LITRO", token);
        assertThat(unknownSort.status()).isEqualTo(400);
        assertThat(tooLarge.status()).isEqualTo(400);
        assertThat(badUnit.status()).isEqualTo(400);
        assertThat(badUnit.code()).isEqualTo("validation_failed");
        assertThat(errorFields(badUnit)).contains("unitOfMeasure");
    }

    @Test
    void patchDeactivatesAndReactivatesKeepingTheProductReadable() {
        String token = buyerToken();
        String id = createProduct(token, "SKU-001", "Viti M6", "PIECE");

        ApiResponse deactivated = patch("/api/v1/products/" + id, body(Map.of("active", false)), token);
        assertThat(deactivated.status()).isEqualTo(200);
        assertThat(deactivated.json().get("active").asBoolean()).isFalse();
        assertThat(get("/api/v1/products/" + id, token).status()).isEqualTo(200);
        assertThat(skus(get("/api/v1/products?active=true", token).json())).isEmpty();
        assertThat(skus(get("/api/v1/products?active=false", token).json())).containsExactly("SKU-001");

        ApiResponse reactivated = patch("/api/v1/products/" + id, body(Map.of("active", true)), token);
        assertThat(reactivated.json().get("active").asBoolean()).isTrue();
    }

    @Test
    void skuCanBeCorrectedButCannotBecomeADuplicate() {
        String token = buyerToken();
        String first = createProduct(token, "SKU-001", "Viti M6", "PIECE");
        createProduct(token, "SKU-002", "Viti M8", "PIECE");

        ApiResponse renamed = patch("/api/v1/products/" + first,
                body(Map.of("sku", "SKU-100", "unitOfMeasure", "box")), token);
        assertThat(renamed.status()).isEqualTo(200);
        assertThat(renamed.json().get("sku").asString()).isEqualTo("SKU-100");
        assertThat(renamed.json().get("unitOfMeasure").asString()).isEqualTo("BOX");

        ApiResponse conflict = patch("/api/v1/products/" + first,
                body(Map.of("sku", "SKU-002")), token);
        assertThat(conflict.status()).isEqualTo(409);
        assertThat(conflict.code()).isEqualTo("product_sku_already_exists");
    }

    @Test
    void productCannotBeDeleted() {
        String token = buyerToken();
        String id = createProduct(token, "SKU-001", "Viti M6", "PIECE");

        ApiResponse response = delete("/api/v1/products/" + id, token);

        assertThat(response.status()).isEqualTo(405);
        assertThat(response.code()).isEqualTo("method_not_allowed");
        assertThat(get("/api/v1/products/" + id, token).status()).isEqualTo(200);
    }

    @Test
    void everyRoleCanReadButOnlyProcurementCanWrite() {
        String pmToken = loginAs("pm@example.com", UserRole.PROCUREMENT_MANAGER);
        String id = createProduct(pmToken, "SKU-001", "Viti M6", "PIECE");

        for (UserRole role : UserRole.values()) {
            String token = loginAs("lettore-" + role.name().toLowerCase(java.util.Locale.ROOT) + "@example.com",
                    role);
            assertThat(get("/api/v1/products", token).status()).isEqualTo(200);
            assertThat(get("/api/v1/products/" + id, token).status()).isEqualTo(200);
        }

        String viewerToken = loginAs("viewer@example.com", UserRole.VIEWER);
        String adminToken = loginAs("admin@example.com", UserRole.ADMIN);
        String payload = productBody("SKU-002", "Viti M8", "PIECE");
        assertThat(post("/api/v1/products", payload, viewerToken).status()).isEqualTo(403);
        assertThat(post("/api/v1/products", payload, adminToken).status()).isEqualTo(403);
        assertThat(patch("/api/v1/products/" + id, body(Map.of("active", false)), adminToken).status())
                .isEqualTo(403);
        assertThat(post("/api/v1/products", payload, null).status()).isEqualTo(401);
    }

    @Test
    void unknownProductReturns404() {
        String token = buyerToken();

        ApiResponse response = get("/api/v1/products/" + UUID.randomUUID(), token);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.code()).isEqualTo("not_found");
    }
}
