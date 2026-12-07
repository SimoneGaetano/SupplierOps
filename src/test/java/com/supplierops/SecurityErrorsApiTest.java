package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Errori di sicurezza e formato uniforme delle risposte.
 *
 * <p>Verifica il punto più delicato di M2: i 401/403 prodotti dai filtri di Spring Security non
 * passano dal {@code @RestControllerAdvice}, quindi devono comunque uscire come
 * {@code application/problem+json} con il campo {@code code}.</p>
 */
class SecurityErrorsApiTest extends AbstractApiIntegrationTest {

    @Test
    void protectedEndpointWithoutTokenReturns401ProblemJson() {
        ApiResponse response = get("/api/v1/users", null);

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("unauthorized");
        assertThat(response.json().get("status").asInt()).isEqualTo(401);
        assertThat(response.body()).doesNotContain("<html", "Whitelabel");
    }

    @Test
    void malformedTokenReturns401ProblemJson() {
        ApiResponse response = get("/api/v1/auth/me", "questo-non-e-un-jwt");

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.code()).isEqualTo("unauthorized");
    }

    @Test
    void buyerGets403OnAdminEndpoints() {
        createUser("buyer@example.com", UserRole.BUYER);
        String accessToken = loginAndGetAccessToken("buyer@example.com");

        ApiResponse list = get("/api/v1/users", accessToken);
        ApiResponse create = post("/api/v1/users",
                body(Map.of("email", "nuovo@example.com", "fullName", "Nuovo Utente",
                        "password", "password-di-test-lunga", "roles", java.util.List.of("BUYER"))),
                accessToken);

        assertThat(list.status()).isEqualTo(403);
        assertThat(list.isProblemJson()).isTrue();
        assertThat(list.code()).isEqualTo("access_denied");
        assertThat(create.status()).isEqualTo(403);
        assertThat(create.code()).isEqualTo("access_denied");
    }

    @Test
    void anonymousGets401AndNot403OnAdminEndpoints() {
        ApiResponse response = post("/api/v1/users",
                body(Map.of("email", "x@example.com", "fullName", "X",
                        "password", "password-di-test-lunga", "roles", java.util.List.of("BUYER"))),
                null);

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.code()).isEqualTo("unauthorized");
    }

    @Test
    void unknownPathWithValidTokenReturns404ProblemJson() {
        createUser("admin@example.com", UserRole.ADMIN);
        String accessToken = loginAndGetAccessToken("admin@example.com");

        ApiResponse response = get("/api/v1/non-esiste", accessToken);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("not_found");
    }

    @Test
    void malformedJsonBodyReturns400ProblemJson() {
        ApiResponse response = post("/api/v1/auth/login", "{ email: ", null);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("malformed_request");
    }

    @Test
    void invalidLoginBodyListsFieldErrors() {
        ApiResponse response = login("non-una-email", "password-qualunque");

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("validation_failed");
        var errors = response.json().get("errors");
        assertThat(errors.isArray()).isTrue();
        assertThat(errors.get(0).get("field").asString()).isEqualTo("email");
    }

    @Test
    void unsupportedMethodReturns405ProblemJson() {
        createUser("admin@example.com", UserRole.ADMIN);
        String accessToken = loginAndGetAccessToken("admin@example.com");

        ApiResponse response = post("/api/v1/auth/me", "{}", accessToken);

        assertThat(response.status()).isEqualTo(405);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("method_not_allowed");
    }
}
