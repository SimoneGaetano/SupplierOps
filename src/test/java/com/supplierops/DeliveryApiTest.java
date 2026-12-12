package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractDeliveryApiTest;

import tools.jackson.databind.JsonNode;

/**
 * Registrazione delle consegne: stato dell'ordine, quantità cumulate e adempimento derivato.
 *
 * <p>Le verifiche importanti non sono i codici di risposta ma i dati: quanto è stato scritto nel
 * database, se una richiesta rifiutata ha lasciato tracce e se lo stato di adempimento corrisponde
 * alle quantità. Un ordine non deve risultare ricevuto con una riga incompleta, e una consegna in
 * eccesso non deve esistere nemmeno per un istante.</p>
 */
class DeliveryApiTest extends AbstractDeliveryApiTest {

    /** Scenario pronto: un ordine approvato con una sola riga da 10 pezzi. */
    private String approvedSingleLineOrder(String buyer, String manager) {
        return approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));
    }

    @Test
    void aPartialDeliveryMarksTheOrderAsPartiallyReceived() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedSingleLineOrder(buyer, manager);
        String lineId = orderLineId(buyer, orderId, "SKU-001");
        String orderNumber = orderDetail(buyer, orderId).get("number").asString();

        ApiResponse response = createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "4")), "Arrivati quattro colli su dieci");

        assertThat(response.status()).as(response.body()).isEqualTo(201);
        assertThat(response.header("Location")).contains("/api/v1/deliveries/");
        JsonNode body = response.json();
        assertThat(body.get("orderId").asString()).isEqualTo(orderId);
        assertThat(body.get("orderNumber").asString()).isEqualTo(orderNumber);
        assertThat(body.get("deliveredAt").asString()).isNotBlank();
        assertThat(body.get("receivedBy").asString()).isNotBlank();
        assertThat(body.get("note").asString()).isEqualTo("Arrivati quattro colli su dieci");
        assertThat(body.get("lines").size()).isEqualTo(1);
        assertThat(body.get("lines").get(0).get("sku").asString()).isEqualTo("SKU-001");
        assertThat(number(body.get("lines").get(0).get("quantityDelivered")))
                .isEqualByComparingTo("4");

        // Il dato che conta è nel database: la riga porta la quantità cumulata, l'ordine lo stato.
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("4");
        assertThat(fulfillmentStatus(orderId)).isEqualTo("PARTIALLY_RECEIVED");
        JsonNode order = orderDetail(buyer, orderId);
        assertThat(order.get("fulfillmentStatus").asString()).isEqualTo("PARTIALLY_RECEIVED");
        assertThat(number(order.get("lines").get(0).get("quantityReceived")))
                .isEqualByComparingTo("4");
        // Le righe complete si vedono: una sola consegna, una sola riga di consegna.
        assertThat(deliveryCount(orderId)).isEqualTo(1);
        assertThat(deliveredTotal(orderId)).isEqualByComparingTo("4");
    }

    @Test
    void theOrderBecomesReceivedOnlyWhenEveryLineIsComplete() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedTwoLineOrder(buyer, manager);
        String firstLine = orderLineId(buyer, orderId, "SKU-001");
        String secondLine = orderLineId(buyer, orderId, "SKU-002");

        // Prima consegna: la riga da 10 è completa, quella da 4 non è ancora arrivata.
        ApiResponse first = createDelivery(buyer, orderId, List.of(deliveredLine(firstLine, "10")));
        assertThat(first.status()).as(first.body()).isEqualTo(201);
        assertThat(fulfillmentStatus(orderId))
                .as("una riga incompleta impedisce RECEIVED")
                .isEqualTo("PARTIALLY_RECEIVED");

        ApiResponse second = createDelivery(buyer, orderId, List.of(deliveredLine(secondLine, "4")));
        assertThat(second.status()).as(second.body()).isEqualTo(201);

        assertThat(fulfillmentStatus(orderId)).isEqualTo("RECEIVED");
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("10");
        assertThat(quantityReceived(orderId, "SKU-002")).isEqualByComparingTo("4");
        assertThat(orderDetail(buyer, orderId).get("fulfillmentStatus").asString())
                .isEqualTo("RECEIVED");
    }

    @Test
    void deliveryIsAllowedOnlyOnApprovedOrders() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        ApiResponse fromDraft = createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "1")));
        assertThat(fromDraft.status()).isEqualTo(409);
        assertThat(fromDraft.code()).isEqualTo("order_not_deliverable");

        assertThat(action(buyer, orderId, "submit").status()).isEqualTo(200);
        ApiResponse fromPending =
                createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "1")));
        assertThat(fromPending.status()).isEqualTo(409);
        assertThat(fromPending.code()).isEqualTo("order_not_deliverable");

        // Nessuno dei due tentativi ha scritto nulla.
        assertThat(deliveryCount(orderId)).isZero();
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("0");
        assertThat(fulfillmentStatus(orderId)).isEqualTo("NOT_STARTED");

        assertThat(action(manager, orderId, "approve").status()).isEqualTo(200);
        assertThat(createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "1"))).status())
                .isEqualTo(201);

        // Un ordine con merce già arrivata non si annulla: la merce è un fatto, e "annullato"
        // significherebbe che l'impegno non esiste più. Lo stato resta quello di prima.
        ApiResponse fromDelivered = action(manager, orderId, "cancel");
        assertThat(fromDelivered.status()).isEqualTo(409);
        assertThat(fromDelivered.code()).isEqualTo("order_has_deliveries");
        assertThat(orderDetail(buyer, orderId).get("status").asString()).isEqualTo("APPROVED");
        assertThat(deliveryCount(orderId)).isEqualTo(1);
    }

    @Test
    void overDeliveryIsRefusedWithoutWritingAnything() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedSingleLineOrder(buyer, manager);
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        ApiResponse tooMuch = createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "11")));
        assertThat(tooMuch.status()).isEqualTo(409);
        assertThat(tooMuch.code()).isEqualTo("quantity_exceeds_ordered");
        assertThat(deliveryCount(orderId)).isZero();
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("0");
        assertThat(fulfillmentStatus(orderId)).isEqualTo("NOT_STARTED");

        assertThat(createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "10"))).status())
                .isEqualTo(201);

        // Nessuna tolleranza: anche un millesimo oltre l'ordinato viene rifiutato.
        ApiResponse again = createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "0.0001")));
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("quantity_exceeds_ordered");
        assertThat(deliveryCount(orderId)).isEqualTo(1);
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("10");
    }

    @Test
    void aRefusedDeliveryLeavesNoTraceOnTheOtherLines() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedTwoLineOrder(buyer, manager);
        String firstLine = orderLineId(buyer, orderId, "SKU-001");
        String secondLine = orderLineId(buyer, orderId, "SKU-002");

        // La prima riga sarebbe valida, la seconda sfora: non deve restare nulla a metà.
        ApiResponse refused = createDelivery(buyer, orderId,
                List.of(deliveredLine(firstLine, "2"), deliveredLine(secondLine, "5")));

        assertThat(refused.status()).isEqualTo(409);
        assertThat(refused.code()).isEqualTo("quantity_exceeds_ordered");
        assertThat(deliveryCount(orderId)).isZero();
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("0");
        assertThat(fulfillmentStatus(orderId)).isEqualTo("NOT_STARTED");

        // La stessa consegna, con la quantità corretta, riesce.
        ApiResponse accepted = createDelivery(buyer, orderId,
                List.of(deliveredLine(firstLine, "2"), deliveredLine(secondLine, "4")));
        assertThat(accepted.status()).as(accepted.body()).isEqualTo(201);
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("2");
        assertThat(quantityReceived(orderId, "SKU-002")).isEqualByComparingTo("4");
    }

    @Test
    void deliveryLinesMustBelongToTheOrder() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedSingleLineOrder(buyer, manager);
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        // Riga inesistente: 404, come per qualunque identificativo che non esiste.
        ApiResponse unknown = createDelivery(buyer, orderId,
                List.of(deliveredLine(UUID.randomUUID().toString(), "1")));
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("not_found");

        // Riga di un altro ordine: le foreign key la accetterebbero, il service no.
        String otherOrderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-002",
                "Dadi M6", "Beta Srl", "IT22222222222", "5", "2.0000"));
        String otherLineId = orderLineId(buyer, otherOrderId, "SKU-002");
        ApiResponse foreign = createDelivery(buyer, orderId,
                List.of(deliveredLine(otherLineId, "1")));
        assertThat(foreign.status()).isEqualTo(404);
        assertThat(foreign.code()).isEqualTo("not_found");

        // La stessa riga due volte nella stessa consegna: registrazione ambigua, rifiutata prima.
        ApiResponse duplicated = createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "1"), deliveredLine(lineId, "1")));
        assertThat(duplicated.status()).isEqualTo(400);
        assertThat(duplicated.code()).isEqualTo("validation_failed");

        assertThat(deliveryCount(orderId)).isZero();
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("0");
    }

    @Test
    void theClientCannotChooseTheFulfillmentStatus() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedSingleLineOrder(buyer, manager);
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        // Un client che prova a dichiarare l'ordine ricevuto non viene ascoltato: i campi non
        // esistono nel contratto e lo stato si ricava dalle quantità.
        Map<String, Object> payload = new HashMap<>();
        payload.put("lines", List.of(deliveredLine(lineId, "4")));
        payload.put("fulfillmentStatus", "RECEIVED");
        payload.put("quantityReceived", 10);

        ApiResponse response =
                post("/api/v1/orders/" + orderId + "/deliveries", body(payload), buyer);

        assertThat(response.status()).as(response.body()).isEqualTo(201);
        assertThat(fulfillmentStatus(orderId)).isEqualTo("PARTIALLY_RECEIVED");
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("4");
    }

    @Test
    void invalidDeliveryPayloadsAreRejected() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedSingleLineOrder(buyer, manager);
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        ApiResponse noLines = createDelivery(buyer, orderId, List.of());
        assertThat(noLines.status()).isEqualTo(400);
        assertThat(noLines.code()).isEqualTo("validation_failed");

        ApiResponse zeroQuantity = createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "0")));
        assertThat(zeroQuantity.status()).isEqualTo(400);
        assertThat(zeroQuantity.code()).isEqualTo("validation_failed");
        assertThat(zeroQuantity.json().get("errors").get(0).get("field").asString())
                .isEqualTo("lines[0].quantity");

        Map<String, Object> withoutLine = new HashMap<>();
        withoutLine.put("quantity", new java.math.BigDecimal("1"));
        ApiResponse missingLineId = createDelivery(buyer, orderId, List.of(withoutLine));
        assertThat(missingLineId.status()).isEqualTo(400);
        assertThat(missingLineId.code()).isEqualTo("validation_failed");

        assertThat(deliveryCount(orderId)).isZero();
    }

    @Test
    void theDeliveryListAndDetailShowWhatArrived() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedSingleLineOrder(buyer, manager);
        String lineId = orderLineId(buyer, orderId, "SKU-001");

        String firstDelivery = deliveredId(createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "3")), "Prima consegna"));
        deliveredId(createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "2")),
                "Seconda consegna"));

        JsonNode list = deliveries(buyer, orderId);
        assertThat(list.size()).isEqualTo(2);
        List<BigDecimal> totals = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            assertThat(list.get(index).get("lineCount").asInt()).isEqualTo(1);
            assertThat(list.get(index).get("deliveredAt").asString()).isNotBlank();
            totals.add(number(list.get(index).get("totalQuantity")));
        }
        // L'ordine dell'elenco è per data decrescente; le quantità si confrontano come insieme.
        assertThat(totals).usingElementComparator(BigDecimal::compareTo)
                .containsExactlyInAnyOrder(new BigDecimal("3"), new BigDecimal("2"));

        JsonNode detail = deliveryDetail(buyer, firstDelivery);
        assertThat(detail.get("orderId").asString()).isEqualTo(orderId);
        assertThat(detail.get("note").asString()).isEqualTo("Prima consegna");
        assertThat(detail.get("lines").size()).isEqualTo(1);
        assertThat(detail.get("lines").get(0).get("purchaseOrderLineId").asString())
                .isEqualTo(lineId);
        assertThat(detail.get("lines").get(0).get("description").asString())
                .isEqualTo("Viti M6");
        assertThat(number(detail.get("lines").get(0).get("quantityDelivered")))
                .isEqualByComparingTo("3");

        ApiResponse unknown = get("/api/v1/deliveries/" + java.util.UUID.randomUUID(), buyer);
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("not_found");
    }

    /**
     * Un numero del corpo JSON, confrontato per valore.
     *
     * <p>La scala con cui un {@link BigDecimal} viene stampato non fa parte del contratto: il test
     * confronta i valori, non il numero di decimali scritti.</p>
     */
    private static BigDecimal number(JsonNode node) {
        return new BigDecimal(node.asString());
    }
}

