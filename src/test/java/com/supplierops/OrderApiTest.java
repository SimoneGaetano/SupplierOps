package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractOrderApiTest;

import tools.jackson.databind.JsonNode;

/**
 * Ordini: creazione dall'offerta selezionata, snapshot, totali e ciclo fino all'approvazione.
 *
 * <p>Il test guarda sempre due cose: la risposta HTTP e lo stato effettivo nel database. Un ordine
 * nasce da un'offerta già aggiudicata, quindi ogni scenario parte dal flusso completo (RFQ, offerta,
 * selezione) costruito con le API reali.</p>
 */
class OrderApiTest extends AbstractOrderApiTest {

    @Test
    void creationBuildsADraftOrderFromTheSelectedOffer() {
        String buyer = buyerToken("buyer@example.com");
        OrderScenario scenario = selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456");

        ApiResponse response = createOrder(buyer, scenario.offerId());

        assertThat(response.status()).isEqualTo(201);
        JsonNode order = response.json();
        assertThat(order.get("number").asString()).matches("PO-\\d{4}-\\d{6}");
        assertThat(order.get("status").asString()).isEqualTo("DRAFT");
        assertThat(order.get("fulfillmentStatus").asString()).isEqualTo("NOT_STARTED");
        assertThat(order.get("supplierName").asString()).isEqualTo("Alfa Srl");
        assertThat(order.get("rfqNumber").asString()).isEqualTo(scenario.rfqNumber());
        assertThat(order.get("currency").asString()).isEqualTo("EUR");
        // 12.3456 * 10 = 123.456, arrotondato HALF_UP a due decimali.
        assertThat(order.get("subtotal").decimalValue()).isEqualByComparingTo("123.46");
        assertThat(order.get("totalAmount").decimalValue()).isEqualByComparingTo("123.46");
        assertThat(order.get("approvedBy").isNull()).isTrue();
        assertThat(order.get("approvedAt").isNull()).isTrue();
        assertThat(response.header("Location"))
                .endsWith("/api/v1/orders/" + order.get("id").asString());

        assertThat(order.get("lines")).hasSize(1);
        JsonNode line = order.get("lines").get(0);
        assertThat(line.get("description").asString()).isEqualTo("Viti M6");
        assertThat(line.get("unitOfMeasure").asString()).isEqualTo("PIECE");
        assertThat(line.get("unitPrice").decimalValue()).isEqualByComparingTo("12.3456");
        // I tempi promessi fanno parte dello snapshot: arrivano dalla riga d'offerta (3 giorni).
        assertThat(line.get("leadTimeDays").asInt()).isEqualTo(3);
        assertThat(line.get("quantityOrdered").decimalValue()).isEqualByComparingTo("10");
        assertThat(line.get("lineTotal").decimalValue()).isEqualByComparingTo("123.46");
        assertThat(line.get("quantityReceived").decimalValue()).isEqualByComparingTo("0");

        assertThat(jdbcTemplate.queryForObject("""
                select lead_time_days_snapshot from purchase_order_line
                 where purchase_order_id = cast(? as uuid)
                """, Integer.class, order.get("id").asString())).isEqualTo(3);

        assertThat(count("purchase_order")).isEqualTo(1);
        assertThat(count("purchase_order_line")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "select created_by from purchase_order where id = cast(? as uuid)", String.class,
                order.get("id").asString())).isNotBlank();
        assertThat(jdbcTemplate.queryForObject(
                "select quantity_received from purchase_order_line", BigDecimal.class))
                .isEqualByComparingTo("0");
    }

    @Test
    void creationRequiresASelectedOfferAndAllowsOneOrderPerOffer() {
        String buyer = buyerToken("buyer@example.com");
        String productId = createProduct(buyer, "SKU-001", "Viti M6");
        String draftSupplier = createSupplier(buyer, "Alfa Srl", "IT11111111111");
        String winnerSupplier = createSupplier(buyer, "Beta Srl", "IT22222222222");
        JsonNode rfq = createSentRfq(buyer, List.of(draftSupplier, winnerSupplier),
                List.of(requestedLine(productId, "3")));
        String rfqId = rfq.get("id").asString();

        // Una bozza non è una dichiarazione: l'ordine può nascere solo da un'offerta selezionata.
        String draftOffer = createOffer(buyer, rfqId, draftSupplier, TODAY.plusDays(10))
                .json().get("id").asString();
        ApiResponse notSelected = createOrder(buyer, draftOffer);
        assertThat(notSelected.status()).isEqualTo(409);
        assertThat(notSelected.code()).isEqualTo("offer_not_selected");

        String winner = submittedOffer(buyer, rfq, winnerSupplier, "5.0000", 1);
        assertThat(post("/api/v1/rfqs/" + rfqId + "/selection", body(Map.of("offerId", winner)),
                buyer).status()).isEqualTo(200);

        assertThat(createOrder(buyer, winner).status()).isEqualTo(201);
        ApiResponse second = createOrder(buyer, winner);
        assertThat(second.status()).isEqualTo(409);
        assertThat(second.code()).isEqualTo("order_already_exists");
        assertThat(count("purchase_order")).isEqualTo(1);
    }

    @Test
    void snapshotSurvivesChangesToOfferProductAndRfqLine() {
        String buyer = buyerToken("buyer@example.com");
        OrderScenario scenario = selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456");
        String orderId = createOrder(buyer, scenario);
        JsonNode before = orderDetail(buyer, orderId);

        // L'offerta è selezionata e non è più modificabile via API: prezzo e quantità cambiano nel
        // database, come farebbe una correzione fatta a mano. Il prodotto si modifica invece dall'API.
        jdbcTemplate.update("update offer_line set unit_price = cast('99.9999' as numeric) "
                + "where offer_id = cast(? as uuid)", scenario.offerId());
        jdbcTemplate.update("update rfq_line set quantity_requested = cast('999' as numeric) "
                + "where rfq_id = cast(? as uuid)", scenario.rfqId());
        ApiResponse renamed = patch("/api/v1/products/" + scenario.productId(),
                body(Map.of("name", "Viti M10", "unitOfMeasure", "BOX")), buyer);
        assertThat(renamed.status()).isEqualTo(200);
        assertThat(renamed.json().get("name").asString()).isEqualTo("Viti M10");

        JsonNode after = orderDetail(buyer, orderId);

        // Le righe sono identiche: descrizione, unità, prezzo, quantità e totale non si rileggono.
        assertThat(after.get("lines")).isEqualTo(before.get("lines"));
        assertThat(after.get("subtotal").decimalValue()).isEqualByComparingTo("123.46");
        assertThat(after.get("totalAmount").decimalValue()).isEqualByComparingTo("123.46");
        JsonNode line = after.get("lines").get(0);
        assertThat(line.get("description").asString()).isEqualTo("Viti M6");
        assertThat(line.get("unitOfMeasure").asString()).isEqualTo("PIECE");
        assertThat(line.get("unitPrice").decimalValue()).isEqualByComparingTo("12.3456");
        assertThat(line.get("quantityOrdered").decimalValue()).isEqualByComparingTo("10");
    }

    @Test
    void oneOrderLinePerOfferLineWithQuantitiesFromTheRfq() {
        String buyer = buyerToken("buyer@example.com");
        String screws = createProduct(buyer, "SKU-001", "Viti M6");
        String shims = createProduct(buyer, "SKU-002", "Spessori");
        String supplierId = createSupplier(buyer, "Alfa Srl", "IT11111111111");
        JsonNode rfq = createSentRfq(buyer, List.of(supplierId),
                List.of(requestedLine(screws, "3"), requestedLine(shims, "2")));
        String rfqId = rfq.get("id").asString();

        String offerId = createdOfferId(createOffer(buyer, rfqId, supplierId, TODAY.plusDays(10)));
        assertThat(put("/api/v1/offers/" + offerId + "/lines", body(Map.of("lines", List.of(
                quotedLine(rfqLineId(rfq, "SKU-001", buyer), "12.3456", 2),
                quotedLine(rfqLineId(rfq, "SKU-002", buyer), "0.0050", 5)))), buyer).status())
                .isEqualTo(200);
        assertThat(post("/api/v1/offers/" + offerId + "/submit", "", buyer).status()).isEqualTo(200);
        assertThat(post("/api/v1/rfqs/" + rfqId + "/selection", body(Map.of("offerId", offerId)),
                buyer).status()).isEqualTo(200);

        JsonNode order = createOrder(buyer, offerId).json();

        // Due righe, ordinate per nome del prodotto, con la quantità presa dalla riga della RFQ.
        assertThat(order.get("lines")).hasSize(2);
        JsonNode first = order.get("lines").get(0);
        assertThat(first.get("description").asString()).isEqualTo("Spessori");
        assertThat(first.get("quantityOrdered").decimalValue()).isEqualByComparingTo("2");
        assertThat(first.get("lineTotal").decimalValue()).isEqualByComparingTo("0.01");
        JsonNode second = order.get("lines").get(1);
        assertThat(second.get("description").asString()).isEqualTo("Viti M6");
        assertThat(second.get("quantityOrdered").decimalValue()).isEqualByComparingTo("3");
        // 12.3456 * 3 = 37.0368, arrotondato a 37.04: si sommano le righe già arrotondate.
        assertThat(second.get("lineTotal").decimalValue()).isEqualByComparingTo("37.04");
        assertThat(order.get("totalAmount").decimalValue()).isEqualByComparingTo("37.05");
    }

    @Test
    void totalsComeFromTheServerAndClientAmountsAreIgnored() {
        String buyer = buyerToken("buyer@example.com");
        // 10.0050 * 2 = 20.0100, arrotondato HALF_UP a 20.01.
        OrderScenario scenario = selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "2", "10.0050");

        ApiResponse response = post("/api/v1/orders", body(Map.of(
                "offerId", scenario.offerId(),
                "subtotal", new BigDecimal("1.00"),
                "totalAmount", new BigDecimal("1.00"))), buyer);

        assertThat(response.status()).isEqualTo(201);
        String orderId = response.json().get("id").asString();
        assertThat(response.json().get("totalAmount").decimalValue())
                .isEqualByComparingTo("20.01");

        // Gli stessi numeri in creazione, dettaglio e lista: i totali sono memorizzati, non derivati.
        JsonNode detail = orderDetail(buyer, orderId);
        assertThat(detail.get("subtotal").decimalValue()).isEqualByComparingTo("20.01");
        assertThat(detail.get("lines").get(0).get("lineTotal").decimalValue())
                .isEqualByComparingTo("20.01");
        JsonNode listItem = get("/api/v1/orders", buyer).json().get("content").get(0);
        assertThat(listItem.get("totalAmount").decimalValue()).isEqualByComparingTo("20.01");
        assertThat(jdbcTemplate.queryForObject(
                "select subtotal from purchase_order where id = cast(? as uuid)", BigDecimal.class,
                orderId)).isEqualByComparingTo("20.01");
    }

    @Test
    void submitRequiresLinesAndCoherentTotalsAndMovesToPendingApproval() {
        String buyer = buyerToken("buyer@example.com");

        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));
        ApiResponse submitted = action(buyer, orderId, "submit");
        assertThat(submitted.status()).isEqualTo(200);
        assertThat(submitted.json().get("status").asString()).isEqualTo("PENDING_APPROVAL");

        ApiResponse again = action(buyer, orderId, "submit");
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("invalid_state_transition");

        // Totali alterati: il documento non è affidabile e non arriva a un approvatore.
        String tamperedId = createOrder(buyer, selectedOffer(buyer, "SKU-002", "Dadi", "Beta Srl",
                "IT22222222222", "1", "5.0000"));
        jdbcTemplate.update("update purchase_order set subtotal = cast('999.99' as numeric), "
                + "total_amount = cast('999.99' as numeric) where id = cast(? as uuid)", tamperedId);
        ApiResponse mismatch = action(buyer, tamperedId, "submit");
        assertThat(mismatch.status()).isEqualTo(409);
        assertThat(mismatch.code()).isEqualTo("order_totals_mismatch");
        assertThat(orderDetail(buyer, tamperedId).get("status").asString()).isEqualTo("DRAFT");

        // Nessuna riga: non c'è nulla da approvare.
        String emptyId = createOrder(buyer, selectedOffer(buyer, "SKU-003", "Rondelle", "Gamma Srl",
                "IT33333333333", "1", "5.0000"));
        jdbcTemplate.update("delete from purchase_order_line where purchase_order_id = cast(? as uuid)",
                emptyId);
        ApiResponse noLines = action(buyer, emptyId, "submit");
        assertThat(noLines.status()).isEqualTo(409);
        assertThat(noLines.code()).isEqualTo("order_not_submittable");
        assertThat(orderDetail(buyer, emptyId).get("status").asString()).isEqualTo("DRAFT");
    }

    @Test
    void cancellationIsAllowedUntilTheOrderIsRejectedOrCancelled() {
        String buyer = buyerToken("buyer@example.com");
        String pm = pmToken("pm@example.com");

        // Da bozza.
        String draftId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "1", "5.0000"));
        ApiResponse cancelled = action(buyer, draftId, "cancel");
        assertThat(cancelled.status()).isEqualTo(200);
        assertThat(cancelled.json().get("status").asString()).isEqualTo("CANCELLED");
        // L'annullamento lascia una data interrogabile, non solo uno stato.
        assertThat(cancelled.json().get("cancelledAt").isNull()).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "select cancelled_at from purchase_order where id = cast(? as uuid)",
                java.sql.Timestamp.class, draftId)).isNotNull();
        ApiResponse again = action(buyer, draftId, "cancel");
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("invalid_state_transition");
        // Un ordine annullato non è più modificabile: nessuna transizione è ammessa.
        ApiResponse afterCancel = action(buyer, draftId, "submit");
        assertThat(afterCancel.status()).isEqualTo(409);

        // In attesa di approvazione.
        String pendingId = createOrder(buyer, selectedOffer(buyer, "SKU-002", "Dadi", "Beta Srl",
                "IT22222222222", "1", "5.0000"));
        assertThat(action(buyer, pendingId, "submit").status()).isEqualTo(200);
        assertThat(action(buyer, pendingId, "cancel").status()).isEqualTo(200);

        // Dopo l'approvazione: l'ordine può non servire più.
        String approvedId = createOrder(buyer, selectedOffer(buyer, "SKU-003", "Rondelle",
                "Gamma Srl", "IT33333333333", "1", "5.0000"));
        assertThat(action(buyer, approvedId, "submit").status()).isEqualTo(200);
        assertThat(action(pm, approvedId, "approve").status()).isEqualTo(200);
        ApiResponse approvedCancel = action(buyer, approvedId, "cancel");
        assertThat(approvedCancel.status()).isEqualTo(200);
        assertThat(approvedCancel.json().get("status").asString()).isEqualTo("CANCELLED");

        // Da rifiutato non si esce.
        String rejectedId = createOrder(buyer, selectedOffer(buyer, "SKU-004", "Bulloni",
                "Delta Srl", "IT44444444444", "1", "5.0000"));
        assertThat(action(buyer, rejectedId, "submit").status()).isEqualTo(200);
        assertThat(post("/api/v1/orders/" + rejectedId + "/reject",
                body(Map.of("reason", "Fuori budget")), pm).status()).isEqualTo(200);
        ApiResponse rejectedCancel = action(buyer, rejectedId, "cancel");
        assertThat(rejectedCancel.status()).isEqualTo(409);
        assertThat(rejectedCancel.code()).isEqualTo("invalid_state_transition");
        assertThat(orderDetail(buyer, rejectedId).get("status").asString()).isEqualTo("REJECTED");
    }

    @Test
    void listIsLightAndFiltersByStatusAndText() {
        String buyer = buyerToken("buyer@example.com");
        String first = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "1", "5.0000"));
        String second = createOrder(buyer, selectedOffer(buyer, "SKU-002", "Dadi", "Beta Srl",
                "IT22222222222", "2", "6.0000"));
        assertThat(action(buyer, second, "submit").status()).isEqualTo(200);

        JsonNode page = get("/api/v1/orders?size=20", buyer).json();
        assertThat(page.get("totalElements").asInt()).isEqualTo(2);
        JsonNode item = page.get("content").get(0);
        assertThat(item.get("number").asString()).isNotBlank();
        assertThat(item.get("supplierName").asString()).isNotBlank();
        assertThat(item.get("status").asString()).isNotBlank();
        assertThat(item.get("fulfillmentStatus").asString()).isEqualTo("NOT_STARTED");
        assertThat(item.get("totalAmount").decimalValue()).isPositive();
        assertThat(item.get("createdAt").asString()).isNotBlank();
        // Lista leggera: nessuna riga nella pagina.
        assertThat(item.has("lines")).isFalse();

        JsonNode pending = get("/api/v1/orders?status=PENDING_APPROVAL", buyer).json();
        assertThat(pending.get("totalElements").asInt()).isEqualTo(1);
        assertThat(pending.get("content").get(0).get("id").asString()).isEqualTo(second);

        // Ricerca sul numero e sul nome del fornitore.
        String number = orderDetail(buyer, first).get("number").asString();
        assertThat(get("/api/v1/orders?q=" + number, buyer).json().get("totalElements").asInt())
                .isEqualTo(1);
        JsonNode bySupplier = get("/api/v1/orders?q=beta", buyer).json();
        assertThat(bySupplier.get("totalElements").asInt()).isEqualTo(1);
        assertThat(bySupplier.get("content").get(0).get("id").asString()).isEqualTo(second);

        // Ordinamento in whitelist e dimensione massima.
        assertThat(get("/api/v1/orders?sort=supplierName,asc", buyer).status()).isEqualTo(400);
        assertThat(get("/api/v1/orders?size=101", buyer).status()).isEqualTo(400);
    }
}
