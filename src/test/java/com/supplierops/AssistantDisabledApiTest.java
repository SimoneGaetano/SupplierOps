package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Assistente spento: senza modello configurato (il caso dei test e della demo pubblica) lo stato è
 * {@code false} per tutti i ruoli e la chat risponde {@code 503 assistant_not_configured}.
 *
 * <p>È il contesto di default, dove le system property di Surefire tengono vuoti indirizzo e
 * modello: nessuna variabile esportata nella shell può accendere l'assistente durante la suite.</p>
 */
class AssistantDisabledApiTest extends AbstractApiIntegrationTest {

    @Test
    void statusIsDisabledForEveryRoleAndCarriesNoConfiguration() {
        for (UserRole role : UserRole.values()) {
            String token = loginAs("disabled-" + role.name().toLowerCase() + "@example.com", role);

            ApiResponse response = get("/api/v1/assistant/status", token);

            assertThat(response.status()).as("GET /assistant/status come %s", role).isEqualTo(200);
            assertThat(response.json().get("enabled").asBoolean()).isFalse();
            assertThat(response.body()).doesNotContain("http").doesNotContain("model");
        }
    }

    @Test
    void chatAnswers503WithAStableCodeWhenNoModelIsConfigured() {
        String buyer = loginAs("disabled-buyer@example.com", UserRole.BUYER);

        ApiResponse response = post("/api/v1/assistant/chat",
                body(Map.of("message", "Che ordini ci sono?")), buyer);

        assertThat(response.status()).isEqualTo(503);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("assistant_not_configured");
        assertThat(detailOf(response)).contains("non configurato");
    }
}
