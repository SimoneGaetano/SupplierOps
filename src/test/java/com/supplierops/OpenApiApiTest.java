package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;

import tools.jackson.databind.JsonNode;

/**
 * OpenAPI/Swagger UI: attivi di default, completi e senza endpoint interni.
 *
 * <p>La descrizione deve contenere tutti i moduli, lo schema {@code bearer} globale e nessun
 * percorso actuator o di test. Swagger UI è pubblica come la descrizione.</p>
 */
class OpenApiApiTest extends AbstractApiIntegrationTest {

    @Test
    void apiDocsArePublicAndDescribeEveryModule() {
        ApiResponse response = get("/v3/api-docs", null);

        assertThat(response.status()).isEqualTo(200);
        JsonNode document = response.json();
        assertThat(document.get("openapi").asString()).startsWith("3.");
        assertThat(document.get("info").get("title").asString()).isEqualTo("SupplierOps API");
        assertThat(document.get("info").get("version").asString()).isNotBlank();

        JsonNode paths = document.get("paths");
        assertThat(paths).isNotNull();
        for (String path : new String[]{
                "/api/v1/auth/login",
                "/api/v1/users",
                "/api/v1/suppliers",
                "/api/v1/products",
                "/api/v1/rfqs",
                "/api/v1/rfqs/{rfqId}/offers",
                "/api/v1/rfqs/{rfqId}/offers/comparison",
                "/api/v1/rfqs/{rfqId}/selection",
                "/api/v1/offers/{id}",
                "/api/v1/orders",
                "/api/v1/orders/{id}",
                "/api/v1/orders/{orderId}/deliveries",
                "/api/v1/deliveries/{id}",
                "/api/v1/orders/{orderId}/incidents",
                "/api/v1/incidents",
                "/api/v1/reports/suppliers",
                "/api/v1/reports/suppliers/{id}",
                "/api/v1/search",
                "/api/v1/intake/offers",
                "/api/v1/assistant/status",
                "/api/v1/assistant/chat"}) {
            assertThat(paths.has(path)).as("percorso mancante: %s", path).isTrue();
        }

        JsonNode bearer = document.get("components").get("securitySchemes").get("bearer");
        assertThat(bearer).isNotNull();
        assertThat(bearer.get("type").asString()).isEqualTo("http");
        assertThat(bearer.get("scheme").asString()).isEqualTo("bearer");
        assertThat(bearer.get("bearerFormat").asString()).isEqualTo("JWT");
        assertThat(document.get("security").get(0).get("bearer")).isNotNull();

        assertThat(response.body()).doesNotContain("\"/actuator/", "\"/api/v1/test", "\"/error\"");
    }

    @Test
    void swaggerUiIsPubliclyReachable() {
        ApiResponse response = get("/swagger-ui/index.html", null);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.body().toLowerCase(java.util.Locale.ROOT)).contains("swagger");
    }

    /**
     * La ricerca globale deve documentare parametri, forma della risposta e un esempio: una barra
     * di ricerca si costruisce leggendo questa descrizione.
     */
    @Test
    void searchEndpointDocumentsParametersSchemaAndExample() {
        ApiResponse response = get("/v3/api-docs", null);
        assertThat(response.status()).isEqualTo(200);
        JsonNode document = response.json();

        JsonNode operation = document.get("paths").get("/api/v1/search").get("get");
        assertThat(operation).as("operazione GET /api/v1/search assente").isNotNull();

        java.util.List<String> parameterNames = new java.util.ArrayList<>();
        operation.get("parameters").forEach(parameter -> parameterNames.add(parameter.get("name").asString()));
        assertThat(parameterNames).containsExactlyInAnyOrder("q", "types");

        JsonNode content = operation.get("responses").get("200").get("content").get("application/json");
        assertThat(content).isNotNull();
        assertThat(content.get("schema").toString()).contains("SearchResponse");
        // springdoc riporta l'esempio come oggetto JSON (non come stringa): serve la sua forma testuale.
        assertThat(content.get("examples").get("ricerca").get("value").toString())
                .contains("\"suppliers\"", "\"incidents\"");

        JsonNode schema = document.get("components").get("schemas").get("SearchResponse");
        assertThat(schema).as("schema SearchResponse assente").isNotNull();
        for (String section : new String[]{"suppliers", "products", "rfqs", "orders", "incidents"}) {
            assertThat(schema.get("properties").has(section))
                    .as("sezione %s nello schema", section).isTrue();
        }
    }
}
