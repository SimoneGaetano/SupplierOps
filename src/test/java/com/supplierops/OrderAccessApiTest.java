package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractOrderApiTest;
import com.supplierops.user.domain.UserRole;

/**
 * Lettura degli ordini: ambito dei record e ruoli.
 *
 * <p>Il buyer vede e muove solo gli ordini nati dalle proprie richieste di offerta; fuori ambito la
 * risposta è 404 e non 403, perché un 403 direbbe che il record esiste. Viewer e amministratore
 * leggono tutto e non scrivono nulla: l'amministratore gestisce utenti e accessi, non gli acquisti.</p>
 */
class OrderAccessApiTest extends AbstractOrderApiTest {

    @Test
    void buyerSeesOnlyOrdersBornFromOwnRfqs() {
        String firstBuyer = buyerToken("buyer.one@example.com");
        OrderScenario scenario = selectedOffer(firstBuyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456");
        String orderId = createOrder(firstBuyer, scenario);

        String secondBuyer = loginAs("buyer.two@example.com", UserRole.BUYER);

        assertThat(get("/api/v1/orders/" + orderId, secondBuyer).status()).isEqualTo(404);
        assertThat(get("/api/v1/orders", secondBuyer).json().get("totalElements").asInt()).isZero();
        assertThat(createOrder(secondBuyer, scenario.offerId()).status()).isEqualTo(404);
        assertThat(action(secondBuyer, orderId, "submit").status()).isEqualTo(404);
        assertThat(action(secondBuyer, orderId, "cancel").status()).isEqualTo(404);

        // Nulla è cambiato: l'ordine è ancora una bozza del primo buyer.
        assertThat(orderDetail(firstBuyer, orderId).get("status").asString()).isEqualTo("DRAFT");

        String manager = pmToken("pm@example.com");
        assertThat(get("/api/v1/orders/" + orderId, manager).status()).isEqualTo(200);
        assertThat(get("/api/v1/orders", manager).json().get("totalElements").asInt()).isEqualTo(1);
    }

    @Test
    void viewerAndAdminReadOrdersButDoNotWrite() {
        String buyer = buyerToken("buyer@example.com");
        OrderScenario scenario = selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456");
        String orderId = createOrder(buyer, scenario);

        for (String role : List.of("viewer", "admin")) {
            String token = loginAs(role + "@example.com",
                    role.equals("viewer") ? UserRole.VIEWER : UserRole.ADMIN);

            assertThat(get("/api/v1/orders", token).status()).isEqualTo(200);
            assertThat(get("/api/v1/orders/" + orderId, token).status()).isEqualTo(200);

            assertThat(createOrder(token, scenario.offerId()).status()).isEqualTo(403);
            assertThat(action(token, orderId, "submit").status()).isEqualTo(403);
            assertThat(action(token, orderId, "cancel").status()).isEqualTo(403);
            // L'approvazione è riservata al procurement manager: nemmeno l'ADMIN può.
            assertThat(action(token, orderId, "approve").status()).isEqualTo(403);
            assertThat(post("/api/v1/orders/" + orderId + "/reject",
                    body(Map.of("reason", "x")), token).status()).isEqualTo(403);
        }

        assertThat(orderDetail(buyer, orderId).get("status").asString()).isEqualTo("DRAFT");
    }

    @Test
    void unknownAndAnonymousRequestsAreRejected() {
        String buyer = buyerToken("buyer@example.com");

        ApiResponse unknown = get("/api/v1/orders/" + UUID.randomUUID(), buyer);
        ApiResponse anonymousList = get("/api/v1/orders", null);
        ApiResponse anonymousCreate = post("/api/v1/orders",
                body(Map.of("offerId", UUID.randomUUID().toString())), null);

        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("not_found");
        assertThat(anonymousList.status()).isEqualTo(401);
        assertThat(anonymousList.isProblemJson()).isTrue();
        assertThat(anonymousList.code()).isEqualTo("unauthorized");
        assertThat(anonymousCreate.status()).isEqualTo(401);
    }
}
