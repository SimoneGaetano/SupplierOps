package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * SPA sulla stessa origine: rotte del browser servono {@code index.html}, le API no.
 *
 * <p>Il file {@code spa/index.html} di prova arriva da {@code src/test/resources}: la cartella
 * {@code classpath:/spa/} è la stessa che in produzione riempie la build Vite. Il controllo
 * importante è il confine: le rotte della pagina cadono su {@code index.html}, mentre un percorso
 * API sconosciuto resta il 404 {@code ProblemDetail} dell'API e Swagger UI resta com'era.</p>
 */
class SpaFallbackApiTest extends AbstractApiIntegrationTest {

    private static final String MARKER = "SPA-INDEX-DI-PROVA";

    @Test
    void browserRoutesAreServedWithTheSpaIndex() {
        for (String path : new String[]{
                "/",
                "/login",
                "/search",
                "/suppliers/" + UUID.randomUUID(),
                "/products/" + UUID.randomUUID(),
                "/reports/" + UUID.randomUUID(),
                "/rotta-sconosciuta"}) {
            ApiResponse response = get(path, null);

            assertThat(response.status()).as("GET %s: %s", path, response.body()).isEqualTo(200);
            assertThat(response.contentType()).as("GET %s", path).startsWith("text/html");
            assertThat(response.body()).as("GET %s", path).contains(MARKER);
        }
    }

    @Test
    void unknownApiPathsKeepTheProblemDetailNotFound() {
        String buyer = loginAs("spa-buyer@example.com", UserRole.BUYER);

        ApiResponse response = get("/api/v1/unknown", buyer);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("not_found");
        assertThat(response.contentType()).doesNotContain("text/html");
        assertThat(response.body()).doesNotContain(MARKER);

        ApiResponse anonymous = get("/api/v1/unknown", null);
        assertThat(anonymous.status()).isEqualTo(401);
    }

    @Test
    void missingFilesAreNotSwallowedByTheSpaFallback() {
        ApiResponse asset = get("/assets/missing-app.js", null);

        assertThat(asset.status()).isEqualTo(404);
        assertThat(asset.contentType()).doesNotContain("text/html");
        assertThat(asset.body()).doesNotContain(MARKER);
    }

    @Test
    void swaggerUiAndActuatorAreUnchanged() {
        assertThat(get("/swagger-ui/index.html", null).status()).isEqualTo(200);

        ApiResponse health = get("/actuator/health", null);
        assertThat(health.status()).isEqualTo(200);
        assertThat(health.json().get("status").asString()).isEqualTo("UP");
        assertThat(get("/actuator/env", null).status()).isEqualTo(401);
    }
}
