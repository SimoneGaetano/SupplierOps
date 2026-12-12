package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractDeliveryApiTest;

/**
 * Due consegne davvero simultanee sullo stesso ordine.
 *
 * <p>La somma delle quantità non è un vincolo della singola riga: senza una serializzazione, due
 * richieste leggerebbero lo stesso valore di partenza e supererebbero insieme il limite. Il test fa
 * partire le due richieste con un {@code CountDownLatch} — niente attese arbitrarie — e poi
 * <strong>verifica il database</strong>: quante consegne esistono, quanto vale la quantità ricevuta,
 * se qualche riga supera l'ordinato. I codici di risposta da soli non direbbero se il dato è sano.</p>
 */
class DeliveryConcurrencyApiTest extends AbstractDeliveryApiTest {

    @Test
    void twoSimultaneousDeliveriesNeverExceedTheOrderedQuantity() throws Exception {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        // Due consegne da 6 su 10 pezzi: insieme sfonderebbero il limite.
        List<ApiResponse> responses = runTogether(() -> createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "6"))));

        assertThat(responses).extracting(ApiResponse::status)
                .containsExactlyInAnyOrder(201, 409);
        ApiResponse conflict = responses.stream()
                .filter(response -> response.status() == 409)
                .findFirst()
                .orElseThrow();
        // La difesa che scatta è il controllo del service sull'ordine bloccato; se il lock non
        // bastasse, il check del database produrrebbe il conflitto generico.
        assertThat(conflict.code()).isIn("quantity_exceeds_ordered", "conflict");

        // Il dato che conta: una sola consegna registrata e nessuna riga oltre l'ordinato.
        assertThat(deliveryCount(orderId)).isEqualTo(1);
        assertThat(deliveredTotal(orderId)).isEqualByComparingTo("6");
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("6");
        assertThat(fulfillmentStatus(orderId)).isEqualTo("PARTIALLY_RECEIVED");
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from purchase_order_line
                 where quantity_received > quantity_ordered
                """, Integer.class)).isZero();
    }

    @Test
    void twoSimultaneousDeliveriesThatFitAreBothRecorded() throws Exception {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        // Due consegne da 5 su 10: insieme sono esattamente l'ordinato, quindi passano entrambe.
        List<ApiResponse> responses = runTogether(() -> createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "5"))));

        assertThat(responses).extracting(ApiResponse::status).containsExactly(201, 201);
        assertThat(deliveryCount(orderId)).isEqualTo(2);
        assertThat(deliveredTotal(orderId)).isEqualByComparingTo("10");
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("10");
        assertThat(fulfillmentStatus(orderId)).isEqualTo("RECEIVED");
    }

    /** Esegue la stessa richiesta due volte, facendole partire insieme. */
    private List<ApiResponse> runTogether(Callable<ApiResponse> request) throws Exception {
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
}
