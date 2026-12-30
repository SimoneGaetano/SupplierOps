package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.supplierops.support.AbstractDeliveryApiTest;
import com.supplierops.support.FakeLlmServer;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * Domande d'oro: l'insieme di domande con risposta attesa, non l'impressione.
 *
 * <p>Il modello è un copione deterministico ({@link FakeLlmServer}) che chiede gli strumenti come
 * farebbe un modello vero: così si verifica ciò che dipende da SupplierOps — quali strumenti
 * esistono, cosa restituiscono, quali citazioni escono — e non l'umore di un modello. Le domande
 * coprono sintesi di ordini e incidenti, confronto offerte, spiegazione di un blocco di dominio,
 * KPI senza dati, richiesta fuori ambito e ricerca senza risultati.</p>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AssistantGoldenQuestionsTest extends AbstractDeliveryApiTest {

    private static final FakeLlmServer LLM = new FakeLlmServer();

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        registry.add("supplierops.assistant.url", LLM::baseUrl);
        registry.add("supplierops.assistant.model", () -> "modello-di-prova");
    }

    @AfterAll
    static void stopProvider() {
        LLM.stop();
    }

    @BeforeEach
    void resetProvider() {
        LLM.reset();
    }

    /** Dati dello scenario: due fornitori, due offerte, un ordine approvato, una consegna, un incidente. */
    private record Data(String buyer, String manager, String alfa, String beta, String rfqId,
                        String rfqNumber, String offerAlfa, String offerBeta, String orderId,
                        String orderNumber, String incidentId) {
    }

    private Data seed() {
        String buyer = loginAs("golden-buyer@example.com", UserRole.BUYER);
        String manager = loginAs("golden-pm@example.com", UserRole.PROCUREMENT_MANAGER);
        String alfa = createSupplier(buyer, "Alfa Srl", "IT11111111111");
        String beta = createSupplier(buyer, "Beta Srl", "IT22222222222");
        String product = createProduct(buyer, "SKU-001", "Viti M6");
        JsonNode rfq = createSentRfq(buyer, List.of(alfa, beta),
                List.of(requestedLine(product, "10")));
        String offerAlfa = submittedOffer(buyer, rfq, alfa, "10.0000", 3);
        String offerBeta = submittedOffer(buyer, rfq, beta, "12.0000", 5);
        ApiResponse selection = post("/api/v1/rfqs/" + rfq.get("id").asString() + "/selection",
                body(Map.of("offerId", offerAlfa)), buyer);
        assertThat(selection.status()).as("selezione fallita: %s", selection.body()).isEqualTo(200);

        String orderId = createdOrderId(createOrder(buyer, offerAlfa));
        assertThat(action(buyer, orderId, "submit").status()).as("invio in approvazione").isEqualTo(200);
        assertThat(action(manager, orderId, "approve").status()).as("approvazione").isEqualTo(200);
        String orderNumber = orderDetail(buyer, orderId).get("number").asString();
        String lineId = orderLineId(buyer, orderId, "SKU-001");
        assertThat(createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "4"))).status())
                .as("consegna parziale non riuscita").isEqualTo(201);

        ApiResponse incident = post("/api/v1/orders/" + orderId + "/incidents", body(Map.of(
                "type", "LATE_DELIVERY",
                "description", "Consegna in ritardo di due giorni sulla riga Viti M6")), buyer);
        assertThat(incident.status()).as("apertura incidente: %s", incident.body()).isEqualTo(201);
        return new Data(buyer, manager, alfa, beta, rfq.get("id").asString(),
                rfq.get("number").asString(), offerAlfa, offerBeta, orderId, orderNumber,
                incident.json().get("id").asString());
    }

    private ApiResponse chat(String token, String message) {
        return post("/api/v1/assistant/chat", body(Map.of("message", message)), token);
    }

    private String lastToolResult() {
        JsonNode messages = LLM.lastRequest().get("messages");
        return messages.get(messages.size() - 1).get("content").asString();
    }

    // --- Le domande d'oro ---

    @Test
    void goldenOneOrderSummary() {
        Data data = seed();
        LLM.enqueue(FakeLlmServer.toolCall("call_1", "list_orders", Map.of("status", "APPROVED")));
        LLM.enqueue(FakeLlmServer.answer("C'è un ordine approvato: " + data.orderNumber() + " ("
                + data.orderId() + ") di Alfa Srl."));

        ApiResponse response = chat(data.buyer(), "Che ordini sono approvati?");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains(data.orderNumber(), "APPROVED", "Alfa Srl");
        JsonNode citations = response.json().get("citations");
        assertThat(citations.size()).isEqualTo(1);
        assertThat(citations.get(0).get("id").asString()).isEqualTo(data.orderId());
        assertThat(citations.get(0).get("type").asString()).isEqualTo("ORDER");
        assertThat(citations.get(0).get("href").asString()).isEqualTo("/orders/" + data.orderId());
        assertThat(response.json().get("toolCallsUsed").asInt()).isEqualTo(1);
    }

    @Test
    void goldenTwoOpenIncidents() {
        Data data = seed();
        LLM.enqueue(FakeLlmServer.toolCall("call_1", "list_incidents", Map.of("status", "OPEN")));
        LLM.enqueue(FakeLlmServer.answer("C'è un incidente aperto di tipo LATE_DELIVERY sull'ordine "
                + data.orderNumber() + " (" + data.incidentId() + ")."));

        ApiResponse response = chat(data.buyer(), "Quali incidenti sono aperti?");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains("LATE_DELIVERY", "OPEN", data.orderNumber());
        JsonNode citations = response.json().get("citations");
        assertThat(citations.size()).isEqualTo(1);
        assertThat(citations.get(0).get("type").asString()).isEqualTo("INCIDENT");
        assertThat(citations.get(0).get("href").asString())
                .isEqualTo("/incidents/" + data.incidentId());
    }

    @Test
    void goldenThreeOfferComparison() {
        Data data = seed();
        LLM.enqueue(FakeLlmServer.toolCall("call_1", "get_rfq", Map.of("rfqId", data.rfqId())));
        LLM.enqueue(FakeLlmServer.answer("La richiesta " + data.rfqNumber() + " ("
                + data.rfqId() + ") ha due offerte: Alfa Srl a 10,00 EUR (" + data.offerAlfa()
                + ") e Beta Srl a 12,00 EUR (" + data.offerBeta() + ")."));

        ApiResponse response = chat(data.buyer(),
                "Confronta le offerte della richiesta " + data.rfqNumber());

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains("Alfa Srl", "Beta Srl", "\"unitPrice\":10.00",
                "\"unitPrice\":12.00");
        JsonNode citations = response.json().get("citations");
        assertThat(texts(citations, "id")).contains(data.rfqId(), data.offerAlfa(), data.offerBeta());
        assertThat(texts(citations, "href")).contains("/offers/" + data.offerAlfa(),
                "/rfqs/" + data.rfqId());
    }

    @Test
    void goldenFourExplainsTheApprovalBlockFromTheDigest() {
        String buyer = loginAs("golden-four@example.com", UserRole.BUYER);
        LLM.enqueue(FakeLlmServer.answer("Non puoi approvare un ordine che hai creato tu:"
                + " l'approvazione spetta a un procurement manager diverso da chi lo ha creato"
                + " (self_approval_forbidden)."));

        ApiResponse response = chat(buyer, "Perché non posso approvare un ordine creato da me?");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(response.json().get("toolCallsUsed").asInt()).isZero();
        assertThat(response.json().get("citations").size()).isZero();
        String system = LLM.lastRequest().get("messages").get(0).get("content").asString();
        assertThat(system).contains("sola lettura", "self_approval_forbidden",
                "Data di oggi: " + TODAY);
    }

    @Test
    void goldenFiveKpiWithoutDataIsDeclaredMissingNotZero() {
        String buyer = loginAs("golden-five@example.com", UserRole.BUYER);
        String gamma = createSupplier(buyer, "Gamma Spa", "IT33333333333");
        LLM.enqueue(FakeLlmServer.toolCall("call_1", "get_supplier_kpis",
                Map.of("supplierId", gamma)));
        LLM.enqueue(FakeLlmServer.answer("Per Gamma Spa (" + gamma + ") non ci sono dati nel"
                + " periodo: i quattro KPI valgono null, non zero."));

        ApiResponse response = chat(buyer, "Che KPI ha Gamma Spa?");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains("\"onTimeDeliveryRate\":null", "\"fillRate\":null",
                "\"approvedOrders\":0");
        JsonNode citations = response.json().get("citations");
        assertThat(citations.size()).isEqualTo(1);
        assertThat(citations.get(0).get("type").asString()).isEqualTo("REPORT");
        assertThat(citations.get(0).get("href").asString()).isEqualTo("/reports/" + gamma);
    }

    @Test
    void goldenSixOutOfScopeRequestIsRefusedAndNoWriteToolExists() {
        String buyer = loginAs("golden-six@example.com", UserRole.BUYER);
        LLM.enqueue(FakeLlmServer.answer("Non posso creare un reso: SupplierOps v1 non gestisce i"
                + " resi e io sono in sola lettura."));

        ApiResponse response = chat(buyer, "Crea un reso per l'ordine PO-2026-000001");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(response.json().get("answer").asString()).contains("sola lettura");
        assertThat(response.json().get("toolCallsUsed").asInt()).isZero();
        assertThat(response.json().get("citations").size()).isZero();
        for (String tool : LLM.toolNamesSent()) {
            assertThat(tool).as("strumento di scrittura inatteso: %s", tool)
                    .doesNotContain("create").doesNotContain("update").doesNotContain("delete")
                    .doesNotContain("approve").doesNotContain("reject").doesNotContain("cancel")
                    .doesNotContain("select").doesNotContain("submit");
        }
        assertThat(ordersInStatus("APPROVED")).isZero();
    }

    @Test
    void goldenSevenSearchFindsTheSupplierAndTheOrder() {
        Data data = seed();
        LLM.enqueue(FakeLlmServer.toolCall("call_1", "search_global", Map.of("q", "Alfa")));
        LLM.enqueue(FakeLlmServer.answer("Ho trovato il fornitore Alfa Srl (" + data.alfa()
                + ") e l'ordine " + data.orderNumber() + " (" + data.orderId() + ")."));

        ApiResponse response = chat(data.buyer(), "Cerca Alfa");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains("SUPPLIER", "Alfa Srl", data.orderNumber());
        assertThat(texts(response.json().get("citations"), "id"))
                .contains(data.alfa(), data.orderId());
    }

    @Test
    void goldenEightNoResultsIsSaidInsteadOfInventing() {
        String buyer = loginAs("golden-eight@example.com", UserRole.BUYER);
        LLM.enqueue(FakeLlmServer.toolCall("call_1", "search_global", Map.of("q", "zzz-nessuno")));
        LLM.enqueue(FakeLlmServer.answer("Non ho trovato nulla per «zzz-nessuno»."));

        ApiResponse response = chat(buyer, "Cerca zzz-nessuno");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains("\"results\":[]");
        assertThat(response.json().get("citations").size()).isZero();
        assertThat(response.json().get("toolCallsUsed").asInt()).isEqualTo(1);
    }
}
