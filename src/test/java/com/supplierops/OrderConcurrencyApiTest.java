package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractOrderApiTest;

/**
 * Concorrenza su invio e annullamento dell'ordine.
 *
 * <p>Le due azioni non hanno un lock pessimistico: la difesa è {@code @Version} sull'ordine. Due
 * richieste simultanee devono produrre una sola transizione e un solo esito positivo; l'altra è un
 * 409. Il test guarda il database, non solo i codici: uno stato e una versione.</p>
 */
class OrderConcurrencyApiTest extends AbstractOrderApiTest {

    @Test
    void concurrentSubmitsProduceASingleTransition() throws Exception {
        String buyer = buyerToken("buyer@example.com");
        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));

        List<ApiResponse> responses = simultaneously(() -> action(buyer, orderId, "submit"));

        assertThat(responses).extracting(ApiResponse::status).containsExactlyInAnyOrder(200, 409);
        assertThat(conflictCode(responses)).isIn("conflict", "invalid_state_transition");
        assertThat(orderDetail(buyer, orderId).get("status").asString())
                .isEqualTo("PENDING_APPROVAL");
        assertThat(ordersInStatus("PENDING_APPROVAL")).isEqualTo(1);
        assertThat(version(orderId)).isEqualTo(1L);
    }

    @Test
    void concurrentCancelsProduceASingleCancellation() throws Exception {
        String buyer = buyerToken("buyer@example.com");
        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));

        List<ApiResponse> responses = simultaneously(() -> action(buyer, orderId, "cancel"));

        assertThat(responses).extracting(ApiResponse::status).containsExactlyInAnyOrder(200, 409);
        assertThat(conflictCode(responses)).isIn("conflict", "invalid_state_transition");
        var detail = orderDetail(buyer, orderId);
        assertThat(detail.get("status").asString()).isEqualTo("CANCELLED");
        assertThat(detail.get("cancelledAt").isNull()).isFalse();
        assertThat(ordersInStatus("CANCELLED")).isEqualTo(1);
        assertThat(version(orderId)).isEqualTo(1L);
    }

    private List<ApiResponse> simultaneously(java.util.concurrent.Callable<ApiResponse> request)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ApiResponse>> futures = new ArrayList<>();
        try {
            for (int attempt = 0; attempt < 2; attempt++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            List<ApiResponse> responses = new ArrayList<>();
            for (Future<ApiResponse> future : futures) {
                responses.add(future.get(60, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            executor.shutdownNow();
        }
    }

    private static String conflictCode(List<ApiResponse> responses) {
        return responses.stream()
                .filter(response -> response.status() == 409)
                .findFirst()
                .orElseThrow()
                .code();
    }

    private long version(String orderId) {
        return jdbcTemplate.queryForObject(
                "select version from purchase_order where id = cast(? as uuid)", Long.class, orderId);
    }
}
