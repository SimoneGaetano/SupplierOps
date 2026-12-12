package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractDeliveryApiTest;
import com.supplierops.user.domain.UserRole;

/**
 * Accesso alle consegne: ambito dei record e ruoli.
 *
 * <p>Le consegne sono una sotto-risorsa dell'ordine, quindi l'ambito è quello dell'ordine: un buyer
 * estraneo riceve 404 e non 403, perché un 403 direbbe che l'ordine esiste. Viewer e amministratore
 * leggono ma non registrano merce: la ricezione è un'operazione di procurement, non di
 * amministrazione.</p>
 */
class DeliveryAccessApiTest extends AbstractDeliveryApiTest {

    @Test
    void deliveriesOfAnotherBuyersOrderLookInexistent() {
        String owner = buyerToken("buyer.one@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(owner, manager, selectedOffer(owner, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(owner, orderId, "SKU-001");
        String deliveryId = deliveredId(createDelivery(owner, orderId,
                List.of(deliveredLine(lineId, "4"))));

        String stranger = loginAs("buyer.two@example.com", UserRole.BUYER);

        assertThat(createDelivery(stranger, orderId, List.of(deliveredLine(lineId, "1"))).status())
                .isEqualTo(404);
        assertThat(get("/api/v1/orders/" + orderId + "/deliveries", stranger).status())
                .isEqualTo(404);
        assertThat(get("/api/v1/deliveries/" + deliveryId, stranger).status()).isEqualTo(404);
        assertThat(get("/api/v1/deliveries/" + UUID.randomUUID(), stranger).status())
                .isEqualTo(404);

        // Nulla è cambiato per il proprietario.
        assertThat(deliveryCount(orderId)).isEqualTo(1);
        assertThat(deliveries(owner, orderId).size()).isEqualTo(1);
    }

    @Test
    void viewerAndAdminReadDeliveriesButDoNotRegisterThem() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(buyer, orderId, "SKU-001");
        String deliveryId = deliveredId(createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "4"))));

        for (String role : List.of("viewer", "admin")) {
            String token = loginAs(role + "@example.com",
                    role.equals("viewer") ? UserRole.VIEWER : UserRole.ADMIN);

            assertThat(get("/api/v1/orders/" + orderId + "/deliveries", token).status())
                    .isEqualTo(200);
            assertThat(get("/api/v1/deliveries/" + deliveryId, token).status()).isEqualTo(200);

            ApiResponse refused = createDelivery(token, orderId, List.of(deliveredLine(lineId, "1")));
            assertThat(refused.status()).isEqualTo(403);
            assertThat(refused.code()).isEqualTo("access_denied");
        }

        // Il procurement manager registra la merce come il buyer operativo.
        assertThat(createDelivery(manager, orderId, List.of(deliveredLine(lineId, "2"))).status())
                .isEqualTo(201);
        assertThat(deliveryCount(orderId)).isEqualTo(2);
    }

    @Test
    void anonymousCannotSeeOrRegisterDeliveries() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        ApiResponse list = get("/api/v1/orders/" + orderId + "/deliveries", null);
        ApiResponse create = createDelivery(null, orderId, List.of(deliveredLine(lineId, "1")));
        ApiResponse detail = get("/api/v1/deliveries/" + UUID.randomUUID(), null);

        assertThat(list.status()).isEqualTo(401);
        assertThat(list.code()).isEqualTo("unauthorized");
        assertThat(create.status()).isEqualTo(401);
        assertThat(detail.status()).isEqualTo(401);
        assertThat(deliveryCount(orderId)).isZero();
    }
}
