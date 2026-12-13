package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractReportApiTest;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * Un solo test end-to-end per l'intero ciclo di procurement.
 *
 * <p>Percorre fornitore e prodotto, richiesta con due fornitori, due offerte, confronto, selezione,
 * ordine, invio, approvazione da un secondo PM, due consegne (parziale e completa), incidente
 * aperto e chiuso e KPI finali. Ogni passaggio verifica lo stato intermedio: un test che guardasse
 * solo l'ultimo codice non distinguerebbe un flusso corretto da uno che ha saltato un passaggio.</p>
 */
class EndToEndFlowTest extends AbstractReportApiTest {

    @Test
    void theWholeProcurementFlowFromSupplierToKpi() {
        String buyer = buyerToken("e2e-buyer@example.com");
        AppUser approver = createUser("e2e-pm@example.com", UserRole.PROCUREMENT_MANAGER);
        String approverToken = loginAndGetAccessToken("e2e-pm@example.com");

        String supplierA = createSupplier(buyer, "Alfa Componenti Srl", "IT11111111111");
        String supplierB = createSupplier(buyer, "Beta Forniture Srl", "IT22222222222");
        String product = createProduct(buyer, "SKU-E2E", "Viti M6 zincate");

        JsonNode rfq = createSentRfq(buyer, List.of(supplierA, supplierB),
                List.of(requestedLine(product, "10")));
        String rfqId = rfq.get("id").asString();
        String offerA = submittedOffer(buyer, rfq, supplierA, "10.0000", 2);
        String offerB = submittedOffer(buyer, rfq, supplierB, "12.5000", 5);

        // Confronto: matrice ordinata per fornitore, nessuna classifica.
        ApiResponse comparisonResponse = get("/api/v1/rfqs/" + rfqId + "/offers/comparison", buyer);
        assertThat(comparisonResponse.status()).isEqualTo(200);
        JsonNode comparison = comparisonResponse.json();
        assertThat(texts(comparison.get("offers"), "supplierName"))
                .containsExactly("Alfa Componenti Srl", "Beta Forniture Srl");
        assertThat(comparison.get("offers").get(0).get("offerId").asString()).isEqualTo(offerA);
        assertThat(comparison.get("offers").get(0).get("total").decimalValue())
                .isEqualByComparingTo("100.00");
        assertThat(comparison.get("offers").get(1).get("total").decimalValue())
                .isEqualByComparingTo("125.00");
        JsonNode quotes = comparison.get("lines").get(0).get("quotes");
        assertThat(quotes.get(0).get("unitPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(quotes.get(0).get("leadTimeDays").asInt()).isEqualTo(2);
        assertThat(quotes.get(1).get("unitPrice").decimalValue()).isEqualByComparingTo("12.5000");

        // Selezione: la richiesta passa ad AWARDED, l'offerta A a SELECTED, la B a REJECTED.
        ApiResponse selection = post("/api/v1/rfqs/" + rfqId + "/selection",
                body(Map.of("offerId", offerA)), buyer);
        assertThat(selection.status()).isEqualTo(200);
        assertThat(selection.json().get("status").asString()).isEqualTo("AWARDED");
        JsonNode offers = get("/api/v1/rfqs/" + rfqId + "/offers", buyer).json();
        assertThat(texts(offers, "status")).containsExactlyInAnyOrder("SELECTED", "REJECTED");

        // Ordine: snapshot completo, totali del server, stato DRAFT.
        ApiResponse createdOrder = createOrder(buyer, offerA);
        assertThat(createdOrder.status()).as("creazione ordine: %s", createdOrder.body()).isEqualTo(201);
        JsonNode order = createdOrder.json();
        String orderId = order.get("id").asString();
        assertThat(order.get("number").asString()).matches("PO-\\d{4}-\\d{6}");
        assertThat(order.get("status").asString()).isEqualTo("DRAFT");
        assertThat(order.get("fulfillmentStatus").asString()).isEqualTo("NOT_STARTED");
        assertThat(order.get("totalAmount").decimalValue()).isEqualByComparingTo("100.00");
        JsonNode orderLine = order.get("lines").get(0);
        String orderLineId = orderLine.get("id").asString();
        assertThat(orderLine.get("description").asString()).isEqualTo("Viti M6 zincate");
        assertThat(orderLine.get("unitOfMeasure").asString()).isEqualTo("PIECE");
        assertThat(orderLine.get("unitPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(orderLine.get("leadTimeDays").asInt()).isEqualTo(2);
        assertThat(orderLine.get("quantityOrdered").decimalValue()).isEqualByComparingTo("10");
        assertThat(orderLine.get("quantityReceived").decimalValue()).isEqualByComparingTo("0");

        // Invio e approvazione da un secondo PM: il creatore non può approvare.
        assertThat(action(buyer, orderId, "submit").status()).isEqualTo(200);
        assertThat(orderDetail(buyer, orderId).get("status").asString())
                .isEqualTo("PENDING_APPROVAL");
        ApiResponse approved = action(approverToken, orderId, "approve");
        assertThat(approved.status()).isEqualTo(200);
        assertThat(approved.json().get("status").asString()).isEqualTo("APPROVED");
        assertThat(approved.json().get("approvedBy").asString()).isEqualTo(approver.getId().toString());
        assertThat(approved.json().get("approvedAt").asString()).isNotBlank();

        // Prima consegna parziale: l'ordine non è ancora completo.
        ApiResponse firstDelivery = createDelivery(buyer, orderId,
                List.of(deliveredLine(orderLineId, "4")), "Prima consegna parziale");
        String firstDeliveryId = deliveredId(firstDelivery);
        assertThat(firstDelivery.json().get("lines").get(0).get("quantityDelivered").decimalValue())
                .isEqualByComparingTo("4");
        JsonNode afterFirst = orderDetail(buyer, orderId);
        assertThat(afterFirst.get("fulfillmentStatus").asString()).isEqualTo("PARTIALLY_RECEIVED");
        assertThat(afterFirst.get("lines").get(0).get("quantityReceived").decimalValue())
                .isEqualByComparingTo("4");
        assertThat(deliveryDetail(buyer, firstDeliveryId).get("orderId").asString()).isEqualTo(orderId);

        // Seconda consegna: la somma completa le righe e l'ordine diventa RECEIVED.
        ApiResponse secondDelivery = createDelivery(buyer, orderId,
                List.of(deliveredLine(orderLineId, "6")), "Seconda consegna");
        deliveredId(secondDelivery);
        JsonNode afterSecond = orderDetail(buyer, orderId);
        assertThat(afterSecond.get("fulfillmentStatus").asString()).isEqualTo("RECEIVED");
        assertThat(afterSecond.get("lines").get(0).get("quantityReceived").decimalValue())
                .isEqualByComparingTo("10");
        assertThat(deliveryCount(orderId)).isEqualTo(2);

        // Incidente aperto e chiuso: non tocca quantità né adempimento.
        ApiResponse opened = createIncident(buyer, orderId, "LATE_DELIVERY",
                "La merce è arrivata oltre il termine promesso");
        String incidentId = openedIncidentId(opened);
        assertThat(opened.json().get("status").asString()).isEqualTo("OPEN");
        JsonNode afterIncident = orderDetail(buyer, orderId);
        assertThat(afterIncident.get("fulfillmentStatus").asString()).isEqualTo("RECEIVED");
        assertThat(afterIncident.get("lines").get(0).get("quantityReceived").decimalValue())
                .isEqualByComparingTo("10");

        ApiResponse resolved = closeIncident(buyer, incidentId, "resolve",
                "Ritardo riconosciuto dal fornitore");
        assertThat(resolved.status()).isEqualTo(200);
        assertThat(resolved.json().get("status").asString()).isEqualTo("RESOLVED");
        assertThat(resolved.json().get("resolvedAt").asString()).isNotBlank();
        assertThat(resolved.json().get("resolutionNote").asString())
                .isEqualTo("Ritardo riconosciuto dal fornitore");

        // KPI finali: un solo fornitore ha ordini approvati oggi, con numeri attesi.
        String window = "?from=" + TODAY + "&to=" + TODAY + "&size=20";
        JsonNode page = reportPage(buyer, window);
        assertThat(page.get("totalElements").asLong()).isEqualTo(1);
        JsonNode metrics = entryOf(page, "Alfa Componenti Srl").get("metrics");
        assertThat(metrics.get("onTimeDeliveryRate").get("value").decimalValue())
                .isEqualByComparingTo("1.0000");
        assertThat(metrics.get("onTimeDeliveryRate").get("numerator").asLong()).isEqualTo(1);
        assertThat(metrics.get("onTimeDeliveryRate").get("denominator").asLong()).isEqualTo(1);
        assertThat(metrics.get("fillRate").get("value").decimalValue())
                .isEqualByComparingTo("1.0000");
        assertThat(metrics.get("fillRate").get("numerator").decimalValue())
                .isEqualByComparingTo("10");
        assertThat(metrics.get("averageLeadTimeDays").get("value").decimalValue())
                .isEqualByComparingTo("0.0000");
        assertThat(metrics.get("incidentRate").get("value").decimalValue())
                .isEqualByComparingTo("1.0000");

        JsonNode detail = supplierReport(buyer, supplierA, "?from=" + TODAY + "&to=" + TODAY);
        JsonNode counts = detail.get("counts");
        assertThat(counts.get("approvedOrders").asLong()).isEqualTo(1);
        assertThat(counts.get("completedOrders").asLong()).isEqualTo(1);
        assertThat(counts.get("deliveredOrders").asLong()).isEqualTo(1);
        assertThat(counts.get("incidentsByType").get("LATE_DELIVERY").asLong()).isEqualTo(1);
        assertThat(counts.get("openIncidents").asLong()).isZero();
    }
}