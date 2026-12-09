package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * API delle richieste di offerta: creazione atomica, composizione della bozza, invio, chiusura e
 * annullamento, con gli errori di validazione e di stato.
 *
 * <p>I test usano HTTP reale e un database reale: l'ordine delle operazioni è quello di un client
 * vero, compresa la verifica con una {@code GET} successiva che un rifiuto non ha cambiato nulla.</p>
 */
class RfqApiTest extends AbstractApiIntegrationTest {

    private String buyerToken() {
        return loginAs("buyer@example.com", UserRole.BUYER);
    }

    private String createSupplier(String token, String name, String vatNumber) {
        ApiResponse response = post("/api/v1/suppliers",
                body(Map.of("name", name, "vatNumber", vatNumber, "countryCode", "IT")), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione fornitore fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    private String createProduct(String token, String sku, String name) {
        ApiResponse response = post("/api/v1/products",
                body(Map.of("sku", sku, "name", name, "unitOfMeasure", "PIECE")), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione prodotto fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    private static Map<String, Object> line(String productId, String quantity) {
        Map<String, Object> line = new HashMap<>();
        line.put("productId", productId);
        line.put("quantity", new BigDecimal(quantity));
        return line;
    }

    /** Payload di creazione: i campi assenti vengono omessi, {@code Map.of} non ammette null. */
    private String rfqPayload(String title, LocalDate dueDate, List<Map<String, Object>> lines,
                              List<String> supplierIds) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("title", title);
        if (dueDate != null) {
            payload.put("dueDate", dueDate.toString());
        }
        payload.put("lines", lines);
        payload.put("suppliers", supplierIds);
        return body(payload);
    }

    private String createRfq(String token, String title, LocalDate dueDate,
                             List<Map<String, Object>> lines, List<String> supplierIds) {
        ApiResponse response = post("/api/v1/rfqs", rfqPayload(title, dueDate, lines, supplierIds), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione RFQ fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    @Test
    void createReturns201WithLocationDraftStatusAndReadableNumber() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String betaId = createSupplier(token, "Beta Srl", "IT22222222222");
        String alfaId = createSupplier(token, "Alfa Srl", "IT11111111111");

        ApiResponse response = post("/api/v1/rfqs", rfqPayload("Viti per officina",
                TODAY.plusDays(10), List.of(line(productId, "12.5")), List.of(betaId, alfaId)), token);

        assertThat(response.status()).isEqualTo(201);
        JsonNode json = response.json();
        assertThat(json.get("status").asString()).isEqualTo("DRAFT");
        assertThat(json.get("number").asString()).matches("^RFQ-\\d{4}-\\d{6}$");
        assertThat(json.get("sentAt").isNull()).isTrue();
        assertThat(response.header("Location"))
                .endsWith("/api/v1/rfqs/" + json.get("id").asString());

        // Righe e destinatari nella stessa risposta, ordinati per nome del prodotto e del fornitore.
        assertThat(skus(json)).containsExactly("SKU-001");
        assertThat(json.get("lines").get(0).get("unitOfMeasure").asString()).isEqualTo("PIECE");
        assertThat(json.get("lines").get(0).get("quantity").decimalValue())
                .isEqualByComparingTo("12.5");
        assertThat(supplierNames(json)).containsExactly("Alfa Srl", "Beta Srl");
        assertThat(json.get("suppliers").get(0).get("active").asBoolean()).isTrue();
        assertThat(json.get("suppliers").get(0).get("invitedAt").asString()).isNotBlank();

        assertThat(count("rfq")).isEqualTo(1);
        assertThat(count("rfq_line")).isEqualTo(1);
        assertThat(count("rfq_invited_supplier")).isEqualTo(2);

        UUID buyerId = userRepository.findByEmailIgnoreCase("buyer@example.com").orElseThrow().getId();
        assertThat(jdbcTemplate.queryForObject("select created_by from rfq", UUID.class))
                .isEqualTo(buyerId);
    }

    @Test
    void creationIsAtomicWhenAProductDoesNotExist() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        ApiResponse response = post("/api/v1/rfqs", rfqPayload("Prodotto mancante", TODAY.plusDays(5),
                List.of(line(productId, "1"), line(UUID.randomUUID().toString(), "2")),
                List.of(supplierId)), token);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.code()).isEqualTo("not_found");
        // Nessun effetto parziale: né documento, né righe, né invitati.
        assertThat(count("rfq")).isZero();
        assertThat(count("rfq_line")).isZero();
        assertThat(count("rfq_invited_supplier")).isZero();
    }

    @Test
    void duplicatedOrUnknownReferencesAreRejected() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        ApiResponse duplicateLine = post("/api/v1/rfqs", rfqPayload("Prodotto ripetuto",
                TODAY.plusDays(5), List.of(line(productId, "1"), line(productId, "2")),
                List.of(supplierId)), token);
        ApiResponse duplicateSupplier = post("/api/v1/rfqs", rfqPayload("Fornitore ripetuto",
                TODAY.plusDays(5), List.of(line(productId, "1")), List.of(supplierId, supplierId)), token);
        ApiResponse unknownSupplier = post("/api/v1/rfqs", rfqPayload("Fornitore inesistente",
                TODAY.plusDays(5), List.of(line(productId, "1")),
                List.of(UUID.randomUUID().toString())), token);

        assertThat(duplicateLine.status()).isEqualTo(409);
        assertThat(duplicateLine.code()).isEqualTo("duplicate_rfq_line");
        assertThat(duplicateSupplier.status()).isEqualTo(409);
        assertThat(duplicateSupplier.code()).isEqualTo("duplicate_rfq_invited_supplier");
        assertThat(unknownSupplier.status()).isEqualTo(404);
        assertThat(unknownSupplier.code()).isEqualTo("not_found");
        assertThat(count("rfq")).isZero();
    }

    @Test
    void linesAreRequiredAndQuantityMustBePositive() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");

        ApiResponse noLines = post("/api/v1/rfqs", rfqPayload("Senza righe", TODAY.plusDays(5),
                List.of(), List.of()), token);
        ApiResponse zeroQuantity = post("/api/v1/rfqs", rfqPayload("Quantità zero", TODAY.plusDays(5),
                List.of(line(productId, "0")), List.of()), token);

        assertThat(noLines.status()).isEqualTo(400);
        assertThat(noLines.code()).isEqualTo("validation_failed");
        assertThat(errorFields(noLines)).contains("lines");
        assertThat(zeroQuantity.status()).isEqualTo(400);
        assertThat(zeroQuantity.code()).isEqualTo("validation_failed");
        assertThat(errorFields(zeroQuantity)).contains("lines[0].quantity");
        assertThat(count("rfq")).isZero();
    }

    @Test
    void linesAndSuppliersAreReplacedInDraft() {
        String token = buyerToken();
        String first = createProduct(token, "SKU-001", "Viti M6");
        String second = createProduct(token, "SKU-002", "Dadi M6");
        String alfa = createSupplier(token, "Alfa", "IT11111111111");
        String beta = createSupplier(token, "Beta", "IT22222222222");
        String rfqId = createRfq(token, "Composizione", TODAY.plusDays(5), List.of(line(first, "1")),
                List.of(alfa));

        ApiResponse lines = put("/api/v1/rfqs/" + rfqId + "/lines",
                body(Map.of("lines", List.of(line(second, "2"), line(first, "7")))), token);
        ApiResponse suppliers = put("/api/v1/rfqs/" + rfqId + "/suppliers",
                body(Map.of("suppliers", List.of(beta))), token);

        assertThat(lines.status()).isEqualTo(200);
        assertThat(skus(lines.json())).containsExactly("SKU-002", "SKU-001");
        assertThat(suppliers.status()).isEqualTo(200);
        assertThat(supplierNames(suppliers.json())).containsExactly("Beta");
        assertThat(count("rfq_line")).isEqualTo(2);
        assertThat(count("rfq_invited_supplier")).isEqualTo(1);

        // Un prodotto inesistente non deve cancellare le righe già presenti.
        ApiResponse unknown = put("/api/v1/rfqs/" + rfqId + "/lines",
                body(Map.of("lines", List.of(line(UUID.randomUUID().toString(), "1")))), token);
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(skus(get("/api/v1/rfqs/" + rfqId, token).json()))
                .containsExactly("SKU-002", "SKU-001");
    }

    @Test
    void editingIsRefusedOutsideDraftAndLeavesTheDocumentUntouched() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String otherProduct = createProduct(token, "SKU-002", "Dadi M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        String otherSupplier = createSupplier(token, "Beta", "IT22222222222");
        String rfqId = createRfq(token, "Composizione", TODAY.plusDays(5), List.of(line(productId, "1")),
                List.of(supplierId));
        assertThat(post("/api/v1/rfqs/" + rfqId + "/send", "", token).status()).isEqualTo(200);

        ApiResponse lines = put("/api/v1/rfqs/" + rfqId + "/lines",
                body(Map.of("lines", List.of(line(otherProduct, "3")))), token);
        ApiResponse suppliers = put("/api/v1/rfqs/" + rfqId + "/suppliers",
                body(Map.of("suppliers", List.of(otherSupplier))), token);
        ApiResponse header = put("/api/v1/rfqs/" + rfqId,
                body(Map.of("title", "Titolo cambiato")), token);

        assertThat(lines.status()).isEqualTo(409);
        assertThat(lines.code()).isEqualTo("rfq_not_editable");
        assertThat(suppliers.status()).isEqualTo(409);
        assertThat(suppliers.code()).isEqualTo("rfq_not_editable");
        assertThat(header.status()).isEqualTo(409);
        assertThat(header.code()).isEqualTo("rfq_not_editable");

        JsonNode after = get("/api/v1/rfqs/" + rfqId, token).json();
        assertThat(after.get("title").asString()).isEqualTo("Composizione");
        assertThat(after.get("status").asString()).isEqualTo("SENT");
        assertThat(skus(after)).containsExactly("SKU-001");
        assertThat(supplierNames(after)).containsExactly("Alfa");
        assertThat(count("rfq_line")).isEqualTo(1);
    }

    @Test
    void sendAcceptsADueDateOfToday() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        // Il confine: "scaduta" significa strettamente prima di oggi, quindi oggi è ancora inviabile.
        String rfqId = createRfq(token, "Scade oggi", TODAY, List.of(line(productId, "1")),
                List.of(supplierId));
        ApiResponse sent = post("/api/v1/rfqs/" + rfqId + "/send", "", token);

        assertThat(sent.status()).isEqualTo(200);
        assertThat(sent.json().get("status").asString()).isEqualTo("SENT");
        assertThat(sent.json().get("dueDate").asString()).isEqualTo(TODAY.toString());
        assertThat(sent.json().get("sentAt").asString()).isNotBlank();
    }

    @Test
    void sendRequiresLinesAnInvitationAndADueDate() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        String withoutSupplier = createRfq(token, "Senza invitati", TODAY.plusDays(3),
                List.of(line(productId, "1")), List.of());
        ApiResponse noSupplier = post("/api/v1/rfqs/" + withoutSupplier + "/send", "", token);
        assertThat(noSupplier.status()).isEqualTo(409);
        assertThat(noSupplier.code()).isEqualTo("rfq_not_sendable");
        assertThat(noSupplier.json().get("detail").asString()).contains("fornitori invitati");

        String withoutDueDate = createRfq(token, "Senza scadenza", null,
                List.of(line(productId, "1")), List.of(supplierId));
        ApiResponse noDueDate = post("/api/v1/rfqs/" + withoutDueDate + "/send", "", token);
        assertThat(noDueDate.status()).isEqualTo(409);
        assertThat(noDueDate.code()).isEqualTo("rfq_not_sendable");
        assertThat(noDueDate.json().get("detail").asString()).contains("scadenza");

        String emptied = createRfq(token, "Righe rimosse", TODAY.plusDays(3),
                List.of(line(productId, "1")), List.of(supplierId));
        assertThat(put("/api/v1/rfqs/" + emptied + "/lines",
                body(Map.of("lines", List.of())), token).status()).isEqualTo(200);
        ApiResponse noLines = post("/api/v1/rfqs/" + emptied + "/send", "", token);
        assertThat(noLines.status()).isEqualTo(409);
        assertThat(noLines.json().get("detail").asString()).contains("righe");

        // Completata la bozza, l'invio riesce e registra sent_at.
        ApiResponse header = put("/api/v1/rfqs/" + withoutDueDate, body(Map.of(
                "title", "Senza scadenza", "dueDate", TODAY.plusDays(4).toString())), token);
        assertThat(header.status()).isEqualTo(200);
        assertThat(header.json().get("dueDate").asString()).isEqualTo(TODAY.plusDays(4).toString());

        ApiResponse sent = post("/api/v1/rfqs/" + withoutDueDate + "/send", "", token);
        assertThat(sent.status()).isEqualTo(200);
        assertThat(sent.json().get("status").asString()).isEqualTo("SENT");
        assertThat(sent.json().get("sentAt").asString()).isNotBlank();
    }

    @Test
    void sendRejectsInactiveSuppliersAndPastDueDates() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        String rfqId = createRfq(token, "Fornitore disattivato", TODAY.plusDays(3),
                List.of(line(productId, "1")), List.of(supplierId));
        assertThat(patch("/api/v1/suppliers/" + supplierId, body(Map.of("active", false)), token).status())
                .isEqualTo(200);

        ApiResponse inactive = post("/api/v1/rfqs/" + rfqId + "/send", "", token);

        assertThat(inactive.status()).isEqualTo(409);
        assertThat(inactive.code()).isEqualTo("inactive_supplier");
        assertThat(get("/api/v1/rfqs/" + rfqId, token).json().get("status").asString())
                .isEqualTo("DRAFT");

        // Riattivato il fornitore, il problema che resta è la scadenza già passata.
        assertThat(patch("/api/v1/suppliers/" + supplierId, body(Map.of("active", true)), token).status())
                .isEqualTo(200);

        String overdue = createRfq(token, "Scadenza passata", TODAY.minusDays(1),
                List.of(line(productId, "2")), List.of(supplierId));
        ApiResponse pastDueDate = post("/api/v1/rfqs/" + overdue + "/send", "", token);

        assertThat(pastDueDate.status()).isEqualTo(409);
        assertThat(pastDueDate.code()).isEqualTo("rfq_not_sendable");
        assertThat(pastDueDate.json().get("detail").asString()).contains("già passata");
        assertThat(get("/api/v1/rfqs/" + overdue, token).json().get("status").asString())
                .isEqualTo("DRAFT");
    }

    @Test
    void closeAndCancelFollowTheStateMachineAndKeepTheStateOnRefusal() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        // Chiudere una bozza non è ammesso: lo stato resta DRAFT anche dopo il rifiuto.
        String draftId = createRfq(token, "Bozza", TODAY.plusDays(3), List.of(line(productId, "1")),
                List.of(supplierId));
        ApiResponse closeDraft = post("/api/v1/rfqs/" + draftId + "/close", "", token);
        assertThat(closeDraft.status()).isEqualTo(409);
        assertThat(closeDraft.code()).isEqualTo("invalid_state_transition");
        assertThat(get("/api/v1/rfqs/" + draftId, token).json().get("status").asString())
                .isEqualTo("DRAFT");

        // Annullare una bozza è ammesso; annullare due volte no.
        ApiResponse cancelDraft = post("/api/v1/rfqs/" + draftId + "/cancel", "", token);
        assertThat(cancelDraft.status()).isEqualTo(200);
        assertThat(cancelDraft.json().get("status").asString()).isEqualTo("CANCELLED");
        assertThat(cancelDraft.json().get("cancelledAt").asString()).isNotBlank();
        ApiResponse cancelAgain = post("/api/v1/rfqs/" + draftId + "/cancel", "", token);
        assertThat(cancelAgain.status()).isEqualTo(409);
        assertThat(cancelAgain.code()).isEqualTo("invalid_state_transition");
        assertThat(get("/api/v1/rfqs/" + draftId, token).json().get("status").asString())
                .isEqualTo("CANCELLED");
    }

    @Test
    void sentRfqCanBeClosedAndThenCancelled() {
        String token = buyerToken();
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        String rfqId = createRfq(token, "Ciclo completo", TODAY.plusDays(3),
                List.of(line(productId, "1")), List.of(supplierId));

        assertThat(post("/api/v1/rfqs/" + rfqId + "/send", "", token).status()).isEqualTo(200);

        // Un secondo invio è un cambio di stato illegale, non un errore di contenuto.
        ApiResponse sendAgain = post("/api/v1/rfqs/" + rfqId + "/send", "", token);
        assertThat(sendAgain.status()).isEqualTo(409);
        assertThat(sendAgain.code()).isEqualTo("invalid_state_transition");
        assertThat(get("/api/v1/rfqs/" + rfqId, token).json().get("status").asString())
                .isEqualTo("SENT");

        ApiResponse closed = post("/api/v1/rfqs/" + rfqId + "/close", "", token);
        assertThat(closed.status()).isEqualTo(200);
        assertThat(closed.json().get("status").asString()).isEqualTo("CLOSED");
        assertThat(closed.json().get("closedAt").asString()).isNotBlank();
        assertThat(closed.json().get("sentAt").asString()).isNotBlank();

        ApiResponse closeAgain = post("/api/v1/rfqs/" + rfqId + "/close", "", token);
        assertThat(closeAgain.status()).isEqualTo(409);
        assertThat(closeAgain.code()).isEqualTo("invalid_state_transition");
        assertThat(get("/api/v1/rfqs/" + rfqId, token).json().get("status").asString())
                .isEqualTo("CLOSED");

        ApiResponse cancelled = post("/api/v1/rfqs/" + rfqId + "/cancel", "", token);
        assertThat(cancelled.status()).isEqualTo(200);
        assertThat(cancelled.json().get("status").asString()).isEqualTo("CANCELLED");
        assertThat(cancelled.json().get("cancelledAt").asString()).isNotBlank();

        // Annullata e aggiudicata sono terminali: nessun endpoint produce AWARDED in questa milestone.
        ApiResponse reopen = post("/api/v1/rfqs/" + rfqId + "/close", "", token);
        assertThat(reopen.status()).isEqualTo(409);
        assertThat(reopen.code()).isEqualTo("invalid_state_transition");
        assertThat(cancelled.json().get("awardedAt").isNull()).isTrue();
    }

    private List<String> errorFields(ApiResponse response) {
        List<String> fields = new ArrayList<>();
        JsonNode errors = response.json().get("errors");
        for (int i = 0; i < errors.size(); i++) {
            fields.add(errors.get(i).get("field").asString());
        }
        return fields;
    }

    private List<String> supplierNames(JsonNode detail) {
        List<String> names = new ArrayList<>();
        JsonNode suppliers = detail.get("suppliers");
        for (int i = 0; i < suppliers.size(); i++) {
            names.add(suppliers.get(i).get("supplierName").asString());
        }
        return names;
    }

    private List<String> skus(JsonNode detail) {
        List<String> skus = new ArrayList<>();
        JsonNode lines = detail.get("lines");
        for (int i = 0; i < lines.size(); i++) {
            skus.add(lines.get(i).get("sku").asString());
        }
        return skus;
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class);
    }
}
