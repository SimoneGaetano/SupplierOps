package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import com.supplierops.support.AbstractOfferApiTest;

import tools.jackson.databind.JsonNode;

/**
 * Concorrenza sull'idempotenza: due chiamate identiche con la stessa chiave.
 *
 * <p>L'idempotenza è una regola di lettura («c'è già un'offerta con questa chiave?») più una
 * scrittura; fra le due c'è una finestra in cui due chiamate possono passare insieme. La difesa è
 * l'indice unico su {@code offer.intake_reference} (insieme all'unicità della coppia
 * richiesta/fornitore): una sola chiamata crea l'offerta, l'altra o legge l'offerta già creata
 * ({@code 200}) oppure riceve un conflitto ({@code 409}).</p>
 *
 * <p>Il test guarda il database: una offerta, due righe, nessun 500. Non usa {@code Thread.sleep}:
 * le due richieste partono insieme da un {@code CountDownLatch}.</p>
 */
class IntakeConcurrencyApiTest extends AbstractOfferApiTest {

    @Value("${supplierops.intake.api-key}")
    private String intakeKey;

    @Test
    void twoSimultaneousCallsWithTheSameKeyCreateASingleOffer() throws Exception {
        String buyer = buyerToken("buyer@example.com");
        String supplierId = createSupplier(buyer, "Officina Alfa S.r.l.", "IT11111111111");
        String first = createProduct(buyer, "SKU-001", "Viti M8 zincate");
        String second = createProduct(buyer, "SKU-002", "Acciaio in barre");
        JsonNode rfq = createSentRfq(buyer, List.of(supplierId),
                List.of(requestedLine(first, "100"), requestedLine(second, "50")));
        String bodyJson = intakeBody(rfq.get("number").asString());
        Map<String, String> headers = new HashMap<>();
        headers.put("X-Intake-Key", intakeKey);
        headers.put("Idempotency-Key", "e".repeat(64));

        List<ApiResponse> responses = simultaneously(() -> requestWithHeaders("POST",
                "/api/v1/intake/offers", bodyJson, headers));

        List<Integer> statuses = responses.stream().map(ApiResponse::status).toList();
        assertThat(statuses).as("esiti: %s", responses.stream().map(ApiResponse::body).toList())
                .hasSize(2)
                .allSatisfy(status -> assertThat(status).isIn(200, 201, 409));
        assertThat(statuses.stream().filter(status -> status == 201).count())
                .as("una sola creazione").isEqualTo(1);
        // Il perdente rilegge l'offerta appena creata con la stessa chiave (200, stesso offerId)
        // oppure arriva al vincolo unico del database (409): in nessun caso nasce un duplicato.
        ApiResponse winner = responses.stream().filter(response -> response.status() == 201)
                .findFirst().orElseThrow();
        for (ApiResponse response : responses) {
            if (response.status() == 200) {
                assertThat(response.json().get("offerId").asString())
                        .isEqualTo(winner.json().get("offerId").asString());
            }
        }
        assertThat(count("offer")).as("una sola offerta").isEqualTo(1);
        assertThat(count("offer_line")).as("le righe della bozza, una volta sola").isEqualTo(2);
    }

    private String intakeBody(String rfqNumber) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("rfqNumber", rfqNumber);
        payload.put("supplierVatNumber", "IT11111111111");
        payload.put("currency", "EUR");
        payload.put("validUntil", TODAY.plusDays(30).toString());
        payload.put("lines", List.of(line("SKU-001", "12.5000", 7), line("SKU-002", "8.2500", 5)));
        return body(payload);
    }

    private static Map<String, Object> line(String sku, String unitPrice, int leadTimeDays) {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("sku", sku);
        line.put("unitPrice", unitPrice);
        line.put("leadTimeDays", leadTimeDays);
        return line;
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
}
