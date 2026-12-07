package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;

/**
 * Actuator: {@code health} e {@code info} sono pubblici ma {@code health} non espone più i
 * dettagli dei componenti; qualunque altro endpoint actuator resta dietro l'autenticazione.
 */
class ActuatorEndpointsApiTest extends AbstractApiIntegrationTest {

    @Test
    void healthIsPublicAndHidesComponentDetails() {
        ApiResponse response = get("/actuator/health", null);

        assertThat(response.status()).isEqualTo(200);
        var json = response.json();
        assertThat(json.get("status").asString()).isEqualTo("UP");
        assertThat(json.has("components")).isFalse();
        assertThat(json.has("groups")).isFalse();
        assertThat(response.body()).doesNotContain("db", "diskSpace", "PostgreSQL");
    }

    @Test
    void infoIsPublic() {
        ApiResponse response = get("/actuator/info", null);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.json().get("app").get("name").asString()).isEqualTo("SupplierOps");
    }

    @Test
    void otherActuatorEndpointsRequireAuthentication() {
        ApiResponse response = get("/actuator/env", null);

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("unauthorized");
    }
}
