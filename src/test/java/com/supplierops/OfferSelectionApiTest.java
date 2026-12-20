package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractOfferApiTest;

import tools.jackson.databind.JsonNode;

/**
 * Selezione dell'offerta vincitrice: la prima operazione irreversibile del progetto.
 *
 * <p>In un'unica transazione cambiano tre record — richiesta, offerta scelta, offerte non scelte —
 * quindi i test verificano sempre due cose: la risposta HTTP e lo stato effettivo nel database.
 * La concorrenza è provata con due richieste davvero simultanee e nessuna attesa arbitraria: due
 * thread partono insieme su un latch, e l'esito ammesso è uno solo.</p>
 */
class OfferSelectionApiTest extends AbstractOfferApiTest {

    private ApiResponse select(String token, String rfqId, String offerId) {
        return post("/api/v1/rfqs/" + rfqId + "/selection", body(Map.of("offerId", offerId)), token);
    }

    private int offersInStatus(String status) {
        return jdbcTemplate.queryForObject(
                "select count(*) from offer where status = ?", Integer.class, status);
    }

    @Test
    void selectionAwardsTheRfqSelectsOneOfferAndRejectsTheOthers() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String alfaId = createSupplier(token, "Alfa Srl", "IT11111111111");
        String betaId = createSupplier(token, "Beta Srl", "IT22222222222");
        JsonNode rfq = createSentRfq(token, List.of(alfaId, betaId),
                List.of(requestedLine(productId, "10")));
        String rfqId = rfq.get("id").asString();

        submittedOffer(token, rfq, alfaId, "10.0000", 3);
        String betaOffer = submittedOffer(token, rfq, betaId, "12.0000", 2);

        ApiResponse response = select(token, rfqId, betaOffer);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.json().get("status").asString()).isEqualTo("AWARDED");
        assertThat(response.json().get("awardedAt").asString()).isNotBlank();

        JsonNode offers = get("/api/v1/rfqs/" + rfqId + "/offers", token).json();
        assertThat(texts(offers, "supplierName")).containsExactly("Alfa Srl", "Beta Srl");
        assertThat(texts(offers, "status")).containsExactly("REJECTED", "SELECTED");
        assertThat(offers.get(0).get("rejectedAt").asString()).isNotBlank();
        assertThat(offers.get(1).get("selectedAt").asString()).isNotBlank();

        // Nessuna cancellazione e nessuno stato perso: due offerte, una per esito.
        assertThat(count("offer")).isEqualTo(2);
        assertThat(offersInStatus("SELECTED")).isEqualTo(1);
        assertThat(offersInStatus("REJECTED")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from rfq where status = 'AWARDED' and awarded_at is not null
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void aSecondSelectionIsRefusedAndNothingChanges() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        String otherSupplierId = createSupplier(token, "Beta", "IT22222222222");
        JsonNode rfq = createSentRfq(token, List.of(supplierId, otherSupplierId),
                List.of(requestedLine(productId, "4")));
        String rfqId = rfq.get("id").asString();

        String winner = submittedOffer(token, rfq, supplierId, "8.0000", 2);
        String loser = submittedOffer(token, rfq, otherSupplierId, "9.0000", 5);
        assertThat(select(token, rfqId, winner).status()).isEqualTo(200);

        ApiResponse again = select(token, rfqId, winner);
        ApiResponse other = select(token, rfqId, loser);

        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("invalid_state_transition");
        assertThat(other.status()).isEqualTo(409);
        // Lo stato verificato dopo la risposta: un vincitore, un rifiuto, la richiesta aggiudicata.
        assertThat(offersInStatus("SELECTED")).isEqualTo(1);
        assertThat(offersInStatus("REJECTED")).isEqualTo(1);
        assertThat(offersInStatus("SUBMITTED")).isZero();
        assertThat(get("/api/v1/rfqs/" + rfqId, token).json().get("status").asString())
                .isEqualTo("AWARDED");
    }

    @Test
    void selectionRequiresASubmittedOfferOfTheSameRfq() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "2")));
        String rfqId = rfq.get("id").asString();
        String draftOffer = createOffer(token, rfqId, supplierId, TODAY.plusDays(5))
                .json().get("id").asString();

        ApiResponse draft = select(token, rfqId, draftOffer);
        ApiResponse unknown = select(token, rfqId, UUID.randomUUID().toString());

        // Un'altra richiesta: l'offerta esiste ma non appartiene a questa, quindi è un 404.
        JsonNode secondRfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "3")));
        String foreignOffer = submittedOffer(token, secondRfq, supplierId, "1.0000", 1);
        ApiResponse foreign = select(token, rfqId, foreignOffer);

        assertThat(draft.status()).isEqualTo(409);
        assertThat(draft.code()).isEqualTo("invalid_state_transition");
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("not_found");
        assertThat(foreign.status()).isEqualTo(404);
        assertThat(get("/api/v1/rfqs/" + rfqId, token).json().get("status").asString())
                .isEqualTo("SENT");
    }

    @Test
    void expiredOfferCannotBeSelectedButAnExpiredRfqDoesNotBlockSelection() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        // Offerta ricevuta in tempo: la scadenza della richiesta non impedisce di aggiudicarla.
        JsonNode onTimeRfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "1")));
        String onTimeRfqId = onTimeRfq.get("id").asString();
        String onTimeOffer = submittedOffer(token, onTimeRfq, supplierId, "5.0000", 1);
        expireRfq(onTimeRfqId);

        ApiResponse awarded = select(token, onTimeRfqId, onTimeOffer);
        assertThat(awarded.status()).isEqualTo(200);
        assertThat(awarded.json().get("status").asString()).isEqualTo("AWARDED");

        // Offerta scaduta: il fornitore ha smesso di garantire il prezzo, quindi non si seleziona.
        JsonNode lateRfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "1")));
        String lateRfqId = lateRfq.get("id").asString();
        String expiredOffer = submittedOffer(token, lateRfq, supplierId, "5.0000", 1);
        expireOffer(expiredOffer);

        ApiResponse refused = select(token, lateRfqId, expiredOffer);
        assertThat(refused.status()).isEqualTo(409);
        assertThat(refused.code()).isEqualTo("offer_expired");
        assertThat(get("/api/v1/rfqs/" + lateRfqId, token).json().get("status").asString())
                .isEqualTo("SENT");
        assertThat(get("/api/v1/offers/" + expiredOffer, token).json().get("expired").asBoolean())
                .isTrue();
    }

    @Test
    void offerValidUntilTodayCanStillBePresentedAndSelected() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "2")));
        String rfqId = rfq.get("id").asString();

        // Il confine della validità: "scaduta" significa strettamente prima di oggi, quindi oggi vale.
        String offerId = createdOfferId(createOffer(token, rfqId, supplierId, TODAY));
        List<Map<String, Object>> lines = new ArrayList<>();
        for (String lineId : rfqLineIds(rfq, token)) {
            lines.add(quotedLine(lineId, "3.0000", 1));
        }
        assertThat(put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", lines)), token).status()).isEqualTo(200);
        assertThat(post("/api/v1/offers/" + offerId + "/submit", "", token).status()).isEqualTo(200);

        ApiResponse awarded = select(token, rfqId, offerId);

        assertThat(awarded.status()).isEqualTo(200);
        assertThat(awarded.json().get("status").asString()).isEqualTo("AWARDED");
        JsonNode selected = get("/api/v1/offers/" + offerId, token).json();
        assertThat(selected.get("status").asString()).isEqualTo("SELECTED");
        assertThat(selected.get("expired").asBoolean()).isFalse();
        assertThat(selected.get("validUntil").asString()).isEqualTo(TODAY.toString());
    }

    @Test
    void concurrentSelectionsProduceASingleWinner() throws Exception {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String alfaId = createSupplier(token, "Alfa", "IT11111111111");
        String betaId = createSupplier(token, "Beta", "IT22222222222");
        JsonNode rfq = createSentRfq(token, List.of(alfaId, betaId),
                List.of(requestedLine(productId, "6")));
        String rfqId = rfq.get("id").asString();
        String alfaOffer = submittedOffer(token, rfq, alfaId, "3.0000", 1);
        String betaOffer = submittedOffer(token, rfq, betaId, "4.0000", 2);

        // Due richieste vere, sullo stesso istante: il latch le fa partire insieme, senza attese.
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ApiResponse>> futures = new ArrayList<>();
        try {
            for (String offerId : List.of(alfaOffer, betaOffer)) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return select(token, rfqId, offerId);
                }));
            }
            start.countDown();
            List<ApiResponse> responses = new ArrayList<>();
            for (Future<ApiResponse> future : futures) {
                responses.add(future.get(60, TimeUnit.SECONDS));
            }

            // Un solo esito positivo; l'altro è un conflitto, non un secondo vincitore.
            assertThat(responses).extracting(ApiResponse::status)
                    .containsExactlyInAnyOrder(200, 409);
            ApiResponse conflict = responses.stream()
                    .filter(response -> response.status() == 409)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.code()).isIn("version_conflict", "invalid_state_transition");
        } finally {
            executor.shutdownNow();
        }

        // L'asserzione che conta è sul database: un vincitore, un rifiuto, una richiesta aggiudicata.
        assertThat(offersInStatus("SELECTED")).isEqualTo(1);
        assertThat(offersInStatus("REJECTED")).isEqualTo(1);
        assertThat(offersInStatus("SUBMITTED")).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from rfq where status = 'AWARDED'", Integer.class)).isEqualTo(1);
        assertThat(get("/api/v1/rfqs/" + rfqId, token).json().get("status").asString())
                .isEqualTo("AWARDED");
    }
}
