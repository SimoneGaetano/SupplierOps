package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Contratto degli errori: {@code ProblemDetail} uniforme su più aree.
 *
 * <p>Copre 400, 404, 405, 409 e 415 con il codice stabile; 401 e 403 hanno una classe dedicata
 * ({@link SecurityMatrixApiTest}). Ogni corpo viene controllato anche per assenza di stack trace,
 * nomi di classi interne e campi di debug.</p>
 */
class ErrorContractApiTest extends AbstractApiIntegrationTest {

    private static final String SUPPLIER_BODY =
            "{\"name\":\"Alfa Srl\",\"vatNumber\":\"IT11111111111\",\"countryCode\":\"IT\"}";

    @Test
    void invalidInputAndUnknownResourcesUseProblemDetailWithStableCodes() {
        String buyer = loginAs("errors-buyer@example.com", UserRole.BUYER);

        ApiResponse invalid = post("/api/v1/suppliers",
                body(Map.of("name", "", "vatNumber", "non-una-partita-iva", "countryCode", "XX")), buyer);
        assertProblem(invalid, 400, "validation_failed");

        for (String path : new String[]{
                "/api/v1/suppliers/" + UUID.randomUUID(),
                "/api/v1/products/" + UUID.randomUUID(),
                "/api/v1/rfqs/" + UUID.randomUUID(),
                "/api/v1/orders/" + UUID.randomUUID(),
                "/api/v1/incidents/" + UUID.randomUUID(),
                "/api/v1/reports/suppliers/" + UUID.randomUUID()}) {
            ApiResponse notFound = get(path, buyer);
            assertProblem(notFound, 404, "not_found");
        }

        ApiResponse wrongMethod = post("/api/v1/auth/me", "{}", buyer);
        assertProblem(wrongMethod, 405, "method_not_allowed");
    }

    @Test
    void conflictCodesAreStableAcrossModules() {
        String buyer = loginAs("errors-buyer@example.com", UserRole.BUYER);
        String admin = loginAs("errors-admin@example.com", UserRole.ADMIN);

        assertThat(post("/api/v1/suppliers", SUPPLIER_BODY, buyer).status()).isEqualTo(201);
        ApiResponse duplicateSupplier = post("/api/v1/suppliers", SUPPLIER_BODY, buyer);
        assertProblem(duplicateSupplier, 409, "supplier_vat_already_exists");

        String product = body(Map.of("sku", "SKU-ERR", "name", "Viti M6", "unitOfMeasure", "PIECE"));
        assertThat(post("/api/v1/products", product, buyer).status()).isEqualTo(201);
        ApiResponse duplicateProduct = post("/api/v1/products", product, buyer);
        assertProblem(duplicateProduct, 409, "product_sku_already_exists");

        String email = "duplicate-" + UUID.randomUUID() + "@example.com";
        String user = body(Map.of("email", email, "fullName", "Utente Duplicato",
                "password", DEFAULT_PASSWORD, "roles", java.util.List.of("BUYER")));
        assertThat(post("/api/v1/users", user, admin).status()).isEqualTo(201);
        ApiResponse duplicateUser = post("/api/v1/users", user, admin);
        assertProblem(duplicateUser, 409, "email_already_exists");
    }

    @Test
    void unsupportedContentTypeReturns415ProblemDetail() {
        String buyer = loginAs("errors-buyer@example.com", UserRole.BUYER);

        ApiResponse response = request("POST", "/api/v1/suppliers", "name=Alfa", "text/plain", buyer);

        assertProblem(response, 415, "unsupported_media_type");
    }

    private static void assertProblem(ApiResponse response, int status, String code) {
        assertThat(response.status()).as("corpo: %s", response.body()).isEqualTo(status);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo(code);
        assertThat(response.json().get("status").asInt()).isEqualTo(status);
        assertThat(response.json().get("detail").asString()).isNotBlank();
        assertThat(response.json().has("trace")).isFalse();

        String body = response.body().toLowerCase(java.util.Locale.ROOT);
        assertThat(body)
                .doesNotContain("exception", "com.supplierops", "org.springframework", "java.", "stacktrace");
    }
}
