package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.supplierops.support.AbstractOrderApiTest;
import com.supplierops.support.FakeLlmServer;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * Ambito dei record anche per l'assistente: i permessi li applica il server, non il modello.
 *
 * <p>Due buyer, un ordine di uno solo. Il secondo chiede all'assistente proprio quell'ordine: lo
 * strumento risponde «non trovato» (come l'API, che per un documento fuori ambito risponde 404) e
 * nessun dato dell'altro buyer arriva mai al provider. Lo stesso vale per gli elenchi, che restano
 * vuoti.</p>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AssistantScopeApiTest extends AbstractOrderApiTest {

    private static final FakeLlmServer LLM = new FakeLlmServer();

    private String ownerToken;
    private String otherToken;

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
    void resetProviderAndBuyers() {
        LLM.reset();
        // I buyer si creano dopo il truncate di ogni test: un token emesso in @BeforeAll punterebbe
        // a un utente cancellato e le scritture fallirebbero sulla chiave esterna dell'audit.
        ownerToken = loginAs("scope-owner@example.com", UserRole.BUYER);
        otherToken = loginAs("scope-other@example.com", UserRole.BUYER);
    }

    private ApiResponse chat(String token, String message) {
        return post("/api/v1/assistant/chat", body(Map.of("message", message)), token);
    }

    private String lastToolResult() {
        JsonNode messages = LLM.lastRequest().get("messages");
        return messages.get(messages.size() - 1).get("content").asString();
    }

    @Test
    void theOtherBuyerGetsNotFoundAndTheirTurnCarriesNoData() {
        OrderScenario scenario = selectedOffer(ownerToken, "SKU-001", "Viti M6", "Alfa Segreta Srl",
                "IT11111111111", "10", "12.3456");
        String orderId = createOrder(ownerToken, scenario);
        String orderNumber = orderDetail(ownerToken, orderId).get("number").asString();

        LLM.enqueue(FakeLlmServer.toolCall("call_1", "get_order", Map.of("orderId", orderId)));
        LLM.enqueue(FakeLlmServer.answer(
                "Non trovo nessun ordine con quell'identificativo tra i documenti visibili."));

        ApiResponse response = chat(otherToken, "Che fine ha fatto l'ordine " + orderId + "?");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(response.json().get("citations").size()).isZero();
        assertThat(lastToolResult()).contains("not_found");
        // Nessun dato dell'altro buyer è mai arrivato al provider: né il numero né il fornitore.
        for (JsonNode message : LLM.lastRequest().get("messages")) {
            String content = message.get("content") == null ? "" : message.get("content").asString();
            assertThat(content).doesNotContain(orderNumber).doesNotContain("Alfa Segreta Srl");
        }
    }

    @Test
    void theOwnerReadsTheOrderAndItsCitations() {
        OrderScenario scenario = selectedOffer(ownerToken, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456");
        String orderId = createOrder(ownerToken, scenario);
        String orderNumber = orderDetail(ownerToken, orderId).get("number").asString();

        LLM.enqueue(FakeLlmServer.toolCall("call_1", "get_order", Map.of("orderId", orderId)));
        LLM.enqueue(FakeLlmServer.answer("L'ordine " + orderNumber + " (" + orderId
                + ") è in bozza, in attesa di essere inviato in approvazione."));

        ApiResponse response = chat(ownerToken, "Com'è messo l'ordine " + orderNumber + "?");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        String toolResult = lastToolResult();
        assertThat(toolResult).contains(orderNumber).contains("Alfa Srl").contains("DRAFT");

        // L'ordine è l'unico documento nominato per identificativo nella risposta: è l'unica citazione.
        JsonNode citations = response.json().get("citations");
        assertThat(citations.size()).isEqualTo(1);
        assertThat(citations.get(0).get("id").asString()).isEqualTo(orderId);
        assertThat(citations.get(0).get("type").asString()).isEqualTo("ORDER");
        assertThat(citations.get(0).get("href").asString()).isEqualTo("/orders/" + orderId);
    }

    @Test
    void theOrderListIsScopedToTheBuyerWhoAsks() {
        OrderScenario scenario = selectedOffer(ownerToken, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456");
        createOrder(ownerToken, scenario);

        LLM.enqueue(FakeLlmServer.toolCall("call_1", "list_orders", Map.of("limit", 5)));
        LLM.enqueue(FakeLlmServer.answer("Non vedo ordini."));
        ApiResponse other = chat(otherToken, "Che ordini ci sono?");
        assertThat(other.status()).as(other.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains("\"total\":0");
        assertThat(other.json().get("citations").size()).isZero();

        LLM.enqueue(FakeLlmServer.toolCall("call_2", "list_orders", Map.of("limit", 5)));
        LLM.enqueue(FakeLlmServer.answer("C'è un ordine in bozza."));
        ApiResponse owner = chat(ownerToken, "Che ordini ci sono?");
        assertThat(owner.status()).as(owner.body()).isEqualTo(200);
        assertThat(lastToolResult()).contains("\"total\":1");
        assertThat(owner.json().get("citations").size()).isEqualTo(1);
    }
}
