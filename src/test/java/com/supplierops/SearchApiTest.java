package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.supplierops.support.AbstractIncidentApiTest;
import com.supplierops.user.domain.UserRole;

import jakarta.persistence.EntityManagerFactory;
import tools.jackson.databind.JsonNode;

/**
 * API della ricerca globale: cinque sezioni, ordinamento deterministico, escaping, ambito dei
 * record, filtro {@code types}, validazione di {@code q} e costo in query.
 *
 * <p>Gli scenari si costruiscono con le API reali (fornitore, prodotto, richiesta inviata, offerta,
 * selezione, ordine approvato, incidente): la ricerca legge gli stessi dati che un utente vede
 * nelle liste, quindi il test verifica anche che l'ambito non cambi passando dalla lista alla
 * barra unica. Le richieste sono HTTP vere su PostgreSQL reale.</p>
 */
class SearchApiTest extends AbstractIncidentApiTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private int vatCounter = 1;

    private String searchPath(String q) {
        return "/api/v1/search?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8);
    }

    private ApiResponse search(String token, String q) {
        return get(searchPath(q), token);
    }

    private static JsonNode section(JsonNode json, String name) {
        JsonNode section = json.get(name);
        assertThat(section).as("sezione %s assente: %s", name, json).isNotNull();
        return section;
    }

    private static List<String> itemLabels(JsonNode section) {
        List<String> labels = new ArrayList<>();
        section.get("items").forEach(item -> labels.add(item.get("label").asString()));
        return labels;
    }

    private static void assertValidationError(ApiResponse response, String field) {
        assertThat(response.status()).as(response.body()).isEqualTo(400);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("validation_failed");
        JsonNode errors = response.json().get("errors");
        assertThat(errors).as("errors[] assente: %s", response.body()).isNotNull();
        assertThat(errors.size()).isGreaterThan(0);
        assertThat(errors.get(0).get("field").asString()).isEqualTo(field);
        assertThat(errors.get(0).get("message").asString()).isNotBlank();
    }

    private String createNamedSupplier(String token, String name) {
        return createSupplier(token, name, String.format(Locale.ROOT, "IT%011d", vatCounter++));
    }

    private record FullScenario(String productId, String supplierId, String rfqId, String rfqNumber,
                                String orderId, String incidentId) {
    }

    /** RFQ in bozza, titolo impostato con PUT e poi inviata: il titolo si congela all'invio. */
    private JsonNode createTitledSentRfq(String token, String title, List<String> supplierIds,
                                         List<Map<String, Object>> lines) {
        JsonNode draft = createRfq(token, lines, supplierIds);
        String rfqId = draft.get("id").asString();
        Map<String, Object> update = new HashMap<>();
        update.put("title", title);
        update.put("dueDate", TODAY.plusDays(10).toString());
        ApiResponse renamed = put("/api/v1/rfqs/" + rfqId, body(update), token);
        assertThat(renamed.status()).as("titolo RFQ non impostato: %s", renamed.body()).isEqualTo(200);
        ApiResponse sent = post("/api/v1/rfqs/" + rfqId + "/send", "", token);
        assertThat(sent.status()).as("invio RFQ non riuscito: %s", sent.body()).isEqualTo(200);
        return sent.json();
    }

    /** Scenario completo che contiene lo stesso termine in tutte e cinque le sezioni. */
    private FullScenario fullScenario(String buyer, String manager, String term) {
        String productId = createProduct(buyer, "SKU-" + term.toUpperCase(Locale.ROOT),
                "Viti " + term);
        String supplierId = createNamedSupplier(buyer,
                Character.toUpperCase(term.charAt(0)) + term.substring(1) + " Srl");
        JsonNode rfq = createTitledSentRfq(buyer, "Forniture " + term, List.of(supplierId),
                List.of(requestedLine(productId, "10")));
        String offerId = submittedOffer(buyer, rfq, supplierId, "12.3456", 3);
        ApiResponse selection = post("/api/v1/rfqs/" + rfq.get("id").asString() + "/selection",
                body(Map.of("offerId", offerId)), buyer);
        assertThat(selection.status()).as("selezione non riuscita: %s", selection.body())
                .isEqualTo(200);
        String orderId = createdOrderId(createOrder(buyer, offerId));
        assertThat(action(buyer, orderId, "submit").status()).isEqualTo(200);
        assertThat(action(manager, orderId, "approve").status()).isEqualTo(200);
        String incidentId = openedIncidentId(createIncident(buyer, orderId, "LATE_DELIVERY",
                "Ritardo " + term + " nella consegna"));
        return new FullScenario(productId, supplierId, rfq.get("id").asString(),
                rfq.get("number").asString(), orderId, incidentId);
    }

    private void assertLiteralMatch(String token, String term, String expectedLabel) {
        ApiResponse response = get(searchPath(term) + "&types=suppliers", token);
        assertThat(response.status()).as(response.body()).isEqualTo(200);
        JsonNode suppliers = section(response.json(), "suppliers");
        assertThat(suppliers.get("total").asLong()).as("totale per %s", term).isEqualTo(1);
        assertThat(itemLabels(suppliers)).containsExactly(expectedLabel);
    }

    @Test
    void anonymousRequestIsRejected() {
        ApiResponse response = get("/api/v1/search?q=ronchi", null);

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("unauthorized");
    }

    @Test
    void everySearchReturnsTheFiveSectionsEvenWhenThereIsNothing() {
        String buyer = buyerToken("buyer@example.com");

        ApiResponse response = search(buyer, "ronchi");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        JsonNode json = response.json();
        assertThat(json.get("query").asString()).isEqualTo("ronchi");
        for (String name : new String[]{"suppliers", "products", "rfqs", "orders", "incidents"}) {
            JsonNode node = section(json, name);
            assertThat(node.get("items").isArray()).as(name).isTrue();
            assertThat(node.get("items").size()).as(name).isZero();
            assertThat(node.get("total").asLong()).as(name).isZero();
        }
    }

    @Test
    void itemsStartingWithTheTermComeFirstAndTheOrderIsStable() {
        String buyer = buyerToken("buyer@example.com");
        createNamedSupplier(buyer, "Beta Ronchi Srl");
        createNamedSupplier(buyer, "Alfa Ronchi Srl");
        createNamedSupplier(buyer, "Ronchi Delta Srl");
        createNamedSupplier(buyer, "Ronchi Alfa Srl");
        createNamedSupplier(buyer, "Gamma Srl");

        String path = searchPath("ronchi") + "&types=suppliers";
        ApiResponse first = get(path, buyer);
        assertThat(first.status()).as(first.body()).isEqualTo(200);
        JsonNode suppliers = section(first.json(), "suppliers");
        assertThat(suppliers.get("total").asLong()).isEqualTo(4);
        assertThat(itemLabels(suppliers)).containsExactly(
                "Ronchi Alfa Srl", "Ronchi Delta Srl", "Alfa Ronchi Srl", "Beta Ronchi Srl");

        // La stessa ricerca due volte dà lo stesso ordine, non solo lo stesso insieme.
        ApiResponse second = get(path, buyer);
        assertThat(second.status()).isEqualTo(200);
        assertThat(section(second.json(), "suppliers").get("items").toString())
                .isEqualTo(suppliers.get("items").toString());
    }

    @Test
    void percentUnderscoreAndEscapeStayLiteralText() {
        String buyer = buyerToken("buyer@example.com");
        createNamedSupplier(buyer, "Sconto 50% Srl");
        createNamedSupplier(buyer, "50 Alpha Srl");
        createNamedSupplier(buyer, "Sconto 500 Srl");
        createNamedSupplier(buyer, "A_B Srl");
        createNamedSupplier(buyer, "AXB Srl");
        createNamedSupplier(buyer, "A!B Srl");
        createNamedSupplier(buyer, "AB Srl");

        assertLiteralMatch(buyer, "50%", "Sconto 50% Srl");
        assertLiteralMatch(buyer, "a_b", "A_B Srl");
        assertLiteralMatch(buyer, "a!b", "A!B Srl");
    }

    @Test
    void everyMatchingSectionReturnsItsFieldsAndAtMostFiveItems() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        FullScenario scenario = fullScenario(buyer, manager, "zebrato");
        for (int index = 1; index <= 6; index++) {
            createNamedSupplier(buyer, "Zebrato " + index + " Srl");
        }

        ApiResponse response = search(buyer, "zebrato");
        assertThat(response.status()).as(response.body()).isEqualTo(200);
        JsonNode json = response.json();
        assertThat(json.get("query").asString()).isEqualTo("zebrato");

        JsonNode suppliers = section(json, "suppliers");
        assertThat(suppliers.get("total").asLong()).isEqualTo(7);
        assertThat(suppliers.get("items").size()).isEqualTo(5);
        JsonNode supplier = suppliers.get("items").get(0);
        assertThat(supplier.get("id").asString()).isNotBlank();
        assertThat(supplier.get("kind").asString()).isEqualTo("SUPPLIER");
        assertThat(supplier.get("label").asString()).startsWith("Zebrato");
        assertThat(supplier.get("detail").asString()).startsWith("IT");
        assertThat(supplier.get("status").asString()).isEqualTo("ACTIVE");

        JsonNode products = section(json, "products");
        assertThat(products.get("total").asLong()).isEqualTo(1);
        JsonNode product = products.get("items").get(0);
        assertThat(product.get("kind").asString()).isEqualTo("PRODUCT");
        assertThat(product.get("label").asString()).isEqualTo("Viti zebrato");
        assertThat(product.get("detail").asString()).isEqualTo("SKU-ZEBRATO");
        assertThat(product.get("status").asString()).isEqualTo("ACTIVE");

        JsonNode rfqs = section(json, "rfqs");
        assertThat(rfqs.get("total").asLong()).isEqualTo(1);
        JsonNode rfq = rfqs.get("items").get(0);
        assertThat(rfq.get("kind").asString()).isEqualTo("RFQ");
        assertThat(rfq.get("label").asString()).isEqualTo(scenario.rfqNumber());
        assertThat(rfq.get("detail").asString()).isEqualTo("Forniture zebrato");
        assertThat(rfq.get("status").asString()).isEqualTo("AWARDED");

        JsonNode orders = section(json, "orders");
        assertThat(orders.get("total").asLong()).isEqualTo(1);
        JsonNode order = orders.get("items").get(0);
        assertThat(order.get("kind").asString()).isEqualTo("ORDER");
        assertThat(order.get("label").asString())
                .isEqualTo(orderDetail(buyer, scenario.orderId()).get("number").asString());
        assertThat(order.get("detail").asString()).isEqualTo("Zebrato Srl");
        assertThat(order.get("status").asString()).isEqualTo("APPROVED");

        JsonNode incidents = section(json, "incidents");
        assertThat(incidents.get("total").asLong()).isEqualTo(1);
        JsonNode incident = incidents.get("items").get(0);
        assertThat(incident.get("kind").asString()).isEqualTo("INCIDENT");
        assertThat(incident.get("label").asString()).isEqualTo("Ritardo zebrato nella consegna");
        assertThat(incident.get("detail").isNull()).isTrue();
        assertThat(incident.get("status").asString()).isEqualTo("OPEN");
    }

    @Test
    void typesLimitsTheSectionsAndLeavesTheOthersEmpty() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        fullScenario(buyer, manager, "zebrato");

        ApiResponse onlyRfqs = get(searchPath("zebrato") + "&types=rfqs", buyer);
        assertThat(onlyRfqs.status()).as(onlyRfqs.body()).isEqualTo(200);
        JsonNode json = onlyRfqs.json();
        assertThat(section(json, "rfqs").get("total").asLong()).isEqualTo(1);
        assertThat(section(json, "rfqs").get("items").size()).isEqualTo(1);
        for (String empty : new String[]{"suppliers", "products", "orders", "incidents"}) {
            assertThat(section(json, empty).get("items").size()).as(empty).isZero();
            assertThat(section(json, empty).get("total").asLong()).as(empty).isZero();
        }

        ApiResponse twoSections = get(searchPath("zebrato") + "&types=suppliers,products", buyer);
        assertThat(twoSections.status()).isEqualTo(200);
        JsonNode two = twoSections.json();
        assertThat(section(two, "suppliers").get("total").asLong()).isEqualTo(1);
        assertThat(section(two, "products").get("total").asLong()).isEqualTo(1);
        for (String empty : new String[]{"rfqs", "orders", "incidents"}) {
            assertThat(section(two, empty).get("total").asLong()).as(empty).isZero();
        }

        // Forma ripetuta, anche in maiuscolo: stessi nomi, stessa risposta.
        ApiResponse repeated = get(searchPath("zebrato") + "&types=SUPPLIERS&types=orders", buyer);
        assertThat(repeated.status()).as(repeated.body()).isEqualTo(200);
        JsonNode repeatedJson = repeated.json();
        assertThat(section(repeatedJson, "suppliers").get("total").asLong()).isEqualTo(1);
        assertThat(section(repeatedJson, "orders").get("total").asLong()).isEqualTo(1);
        assertThat(section(repeatedJson, "products").get("total").asLong()).isZero();
        assertThat(section(repeatedJson, "rfqs").get("total").asLong()).isZero();

        assertValidationError(get(searchPath("zebrato") + "&types=utenti", buyer), "types");
    }

    @Test
    void incidentsAreFoundByDescriptionAndResolutionNote() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        FullScenario scenario = fullScenario(buyer, manager, "zebrato");

        ApiResponse byDescription = get(searchPath("zebrato") + "&types=incidents", buyer);
        assertThat(byDescription.status()).isEqualTo(200);
        JsonNode open = section(byDescription.json(), "incidents");
        assertThat(open.get("total").asLong()).isEqualTo(1);
        assertThat(open.get("items").get(0).get("label").asString())
                .isEqualTo("Ritardo zebrato nella consegna");
        assertThat(open.get("items").get(0).get("detail").isNull()).isTrue();
        assertThat(open.get("items").get(0).get("status").asString()).isEqualTo("OPEN");

        assertThat(closeIncident(buyer, scenario.incidentId(), "resolve",
                "Sostituzione concordata con rimborso").status()).isEqualTo(200);

        ApiResponse byNote = get(searchPath("rimborso") + "&types=incidents", buyer);
        assertThat(byNote.status()).as(byNote.body()).isEqualTo(200);
        JsonNode resolved = section(byNote.json(), "incidents");
        assertThat(resolved.get("total").asLong()).isEqualTo(1);
        JsonNode item = resolved.get("items").get(0);
        assertThat(item.get("id").asString()).isEqualTo(scenario.incidentId());
        assertThat(item.get("detail").asString()).isEqualTo("Sostituzione concordata con rimborso");
        assertThat(item.get("status").asString()).isEqualTo("RESOLVED");
    }

    @Test
    void buyerSeesOnlyOwnDocumentsAndTheTotalDoesNotCountHiddenRecords() {
        String firstBuyer = buyerToken("buyer.one@example.com");
        String manager = pmToken("pm@example.com");
        FullScenario first = fullScenario(firstBuyer, manager, "zebrato");

        String secondBuyer = loginAs("buyer.two@example.com", UserRole.BUYER);
        JsonNode secondRfq = createTitledSentRfq(secondBuyer, "Forniture zebrato bis",
                List.of(first.supplierId()), List.of(requestedLine(first.productId(), "5")));

        // Primo buyer: solo i propri documenti transazionali; anagrafiche condivise visibili.
        JsonNode ownOne = search(firstBuyer, "zebrato").json();
        assertThat(section(ownOne, "suppliers").get("total").asLong()).isEqualTo(1);
        assertThat(section(ownOne, "products").get("total").asLong()).isEqualTo(1);
        assertThat(section(ownOne, "rfqs").get("total").asLong()).isEqualTo(1);
        assertThat(itemLabels(section(ownOne, "rfqs"))).containsExactly(first.rfqNumber());
        assertThat(section(ownOne, "orders").get("total").asLong()).isEqualTo(1);
        assertThat(section(ownOne, "incidents").get("total").asLong()).isEqualTo(1);

        // Secondo buyer: vede la propria RFQ e le anagrafiche, non l'ordine o l'incidente altrui.
        JsonNode ownTwo = search(secondBuyer, "zebrato").json();
        assertThat(section(ownTwo, "suppliers").get("total").asLong()).isEqualTo(1);
        assertThat(section(ownTwo, "products").get("total").asLong()).isEqualTo(1);
        assertThat(section(ownTwo, "rfqs").get("total").asLong()).isEqualTo(1);
        assertThat(itemLabels(section(ownTwo, "rfqs")))
                .containsExactly(secondRfq.get("number").asString());
        assertThat(section(ownTwo, "orders").get("items").size()).isZero();
        assertThat(section(ownTwo, "orders").get("total").asLong()).isZero();
        assertThat(section(ownTwo, "incidents").get("items").size()).isZero();
        assertThat(section(ownTwo, "incidents").get("total").asLong()).isZero();

        // PM, ADMIN e VIEWER vedono tutto: due richieste, un ordine, un incidente.
        List<String> globalTokens = List.of(
                manager,
                loginAs("admin@example.com", UserRole.ADMIN),
                loginAs("viewer@example.com", UserRole.VIEWER));
        for (String token : globalTokens) {
            ApiResponse global = search(token, "zebrato");
            assertThat(global.status()).isEqualTo(200);
            JsonNode json = global.json();
            assertThat(section(json, "rfqs").get("total").asLong()).isEqualTo(2);
            assertThat(section(json, "orders").get("total").asLong()).isEqualTo(1);
            assertThat(section(json, "incidents").get("total").asLong()).isEqualTo(1);
        }
    }

    @Test
    void invalidQueryOrTypesAreRejectedWithProblemDetail() {
        String buyer = buyerToken("buyer@example.com");

        assertValidationError(get("/api/v1/search", buyer), "q");
        assertValidationError(get("/api/v1/search?q=", buyer), "q");
        assertValidationError(get("/api/v1/search?q=%20%20%20", buyer), "q");
        assertValidationError(get(searchPath("a".repeat(101)), buyer), "q");

        // I confini validi: una lettera sola e 100 caratteri passano.
        assertThat(get(searchPath("a"), buyer).status()).isEqualTo(200);
        assertThat(get(searchPath("a".repeat(100)), buyer).status()).isEqualTo(200);
    }

    @Test
    void oneSearchQueryAndOneCountPerSectionAreExecuted() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        fullScenario(buyer, manager, "zebrato");
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        statistics.clear();
        ApiResponse all = search(buyer, "zebrato");
        assertThat(all.status()).isEqualTo(200);
        assertThat(section(all.json(), "suppliers").get("items").size()).isEqualTo(1);
        // Cinque sezioni: una ricerca e un conteggio ciascuna, nessuna query per voce.
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(10);

        statistics.clear();
        ApiResponse onlyRfqs = get(searchPath("zebrato") + "&types=rfqs", buyer);
        assertThat(onlyRfqs.status()).isEqualTo(200);
        // Le sezioni non richieste non interrogano il database.
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);

        statistics.clear();
        ApiResponse twoSections = get(searchPath("zebrato") + "&types=suppliers,orders", buyer);
        assertThat(twoSections.status()).isEqualTo(200);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
    }
}
