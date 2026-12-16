package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import com.supplierops.support.AbstractOfferApiTest;

import tools.jackson.databind.JsonNode;

/**
 * Intake di un'offerta: contratto stretto, idempotenza e bozza da presentare.
 *
 * <p>I casi seguono i criteri della milestone: la bozza nasce {@code DRAFT} con
 * {@code source=INTAKE}, il buyer la presenta con l'endpoint normale e la ritrova nel confronto;
 * ogni incoerenza produce un {@code 422} con <strong>tutti</strong> i problemi e nessuna scrittura;
 * la stessa chiave di idempotenza restituisce la stessa offerta e un contenuto diverso è un
 * {@code 409}.</p>
 *
 * <p>La chiave dell'endpoint arriva dalla configurazione dei test, non dal codice: è lo stesso
 * header che invierebbe la pipeline. Dopo ogni rifiuto si controlla il numero di offerte nel
 * database, perché «nessuna scrittura» è un'affermazione da verificare, non da dichiarare.</p>
 */
class IntakeApiTest extends AbstractOfferApiTest {

    @Value("${supplierops.intake.api-key}")
    private String intakeKey;

    @Test
    void theIntakeCreatesADraftThatTheBuyerPresentsAndFindsInTheComparison() {
        IntakeScenario scenario = scenario("buyer@example.com");
        String key = documentKey("a1");
        ApiResponse created = intake(validBody(scenario), key);

        assertThat(created.status()).as("creazione di intake: %s", created.body()).isEqualTo(201);
        JsonNode body = created.json();
        String offerId = body.get("offerId").asString();
        assertThat(body.get("status").asString()).isEqualTo("DRAFT");
        assertThat(body.get("source").asString()).isEqualTo("INTAKE");
        assertThat(body.get("rfqNumber").asString()).isEqualTo(scenario.rfqNumber());
        assertThat(body.get("supplierVatNumber").asString()).isEqualTo("IT11111111111");
        assertThat(body.get("lineCount").asInt()).isEqualTo(2);
        assertThat(created.header("Location")).as("Location della bozza")
                .endsWith("/api/v1/offers/" + offerId);

        // Nel database: bozza, provenienza di intake, chiave di idempotenza, nessun utente artefice.
        Map<String, Object> row = jdbcTemplate.queryForMap("""
                select status, source, intake_reference, created_by from offer
                 where id = cast(? as uuid)
                """, offerId);
        assertThat(row.get("status")).isEqualTo("DRAFT");
        assertThat(row.get("source")).isEqualTo("INTAKE");
        assertThat(row.get("intake_reference")).isEqualTo(key);
        assertThat(row.get("created_by")).as("created_by non attribuito a una persona").isNull();

        // Il buyer la trova fra le offerte della richiesta, non ancora presentata.
        JsonNode list = get("/api/v1/rfqs/" + scenario.rfqId() + "/offers", scenario.buyer()).json();
        assertThat(list.size()).isEqualTo(1);
        assertThat(list.get(0).get("status").asString()).isEqualTo("DRAFT");
        assertThat(list.get(0).get("source").asString()).isEqualTo("INTAKE");
        JsonNode detail = get("/api/v1/offers/" + offerId, scenario.buyer()).json();
        assertThat(detail.get("intakeReference").asString()).isEqualTo(key);
        assertThat(detail.get("lines").size()).isEqualTo(2);
        assertThat(detail.get("total").decimalValue()).isEqualByComparingTo("1662.50");

        // La presentazione è un atto del buyer: l'intake non l'ha fatta.
        ApiResponse submitted = post("/api/v1/offers/" + offerId + "/submit", "", scenario.buyer());
        assertThat(submitted.status()).as("presentazione: %s", submitted.body()).isEqualTo(200);
        assertThat(submitted.json().get("status").asString()).isEqualTo("SUBMITTED");

        // E ora l'offerta compare nel confronto, con il prezzo dichiarato dal documento.
        JsonNode comparison = get("/api/v1/rfqs/" + scenario.rfqId() + "/offers/comparison",
                scenario.buyer()).json();
        assertThat(comparison.get("offers").size()).isEqualTo(1);
        assertThat(comparison.get("offers").get(0).get("offerId").asString()).isEqualTo(offerId);
        JsonNode comparisonLine = comparisonLineOf(comparison, "SKU-001");
        JsonNode quote = comparisonLine.get("quotes").get(0);
        assertThat(quote.get("unitPrice").decimalValue()).isEqualByComparingTo("12.5000");
        assertThat(quote.get("leadTimeDays").asInt()).isEqualTo(7);
    }

    @Test
    void aFieldTheExtractionDidNotDetermineIsListedAmongTheProblems() {
        IntakeScenario scenario = scenario("buyer@example.com");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("rfqNumber", scenario.rfqNumber());
        payload.put("supplierVatNumber", "IT11111111111");
        payload.put("currency", null);
        payload.put("validUntil", null);
        payload.put("lines", List.of(line("SKU-001", null, 7), line("SKU-002", "8.2500", 5)));

        ApiResponse response = intake(body(payload), documentKey("a2"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("intake_validation_failed");
        assertThat(fields(response)).contains("currency", "validUntil", "lines[0].unitPrice");
        assertThat(messageFor(response, "validUntil")).contains("obbligatorio");
        assertThat(messageFor(response, "lines[0].unitPrice")).contains("obbligatorio");
        assertThat(count("offer")).as("nessuna offerta scritta").isZero();
    }

    @Test
    void everyIncoherenceIsReportedTogetherAndNothingIsWritten() {
        String buyer = buyerToken("buyer@example.com");
        String invited = createSupplier(buyer, "Officina Alfa S.r.l.", "IT11111111111");
        createSupplier(buyer, "Metalli Beta S.p.A.", "IT22222222222");
        String first = createProduct(buyer, "SKU-001", "Viti M8 zincate");
        String second = createProduct(buyer, "SKU-002", "Acciaio in barre");
        // Richiesta lasciata in bozza: non è stata inviata, quindi non accetta offerte.
        JsonNode draft = createRfq(buyer,
                List.of(requestedLine(first, "100"), requestedLine(second, "50")), List.of(invited));

        ApiResponse response = intake(offerBody(draft.get("number").asString(),
                "IT22222222222", "USD", TODAY.minusDays(1),
                List.of(line("SKU-999", "0", -2), line("SKU-001", "12.5000", 7))), documentKey("b2"));

        assertThat(response.status()).as("esito: %s", response.body()).isEqualTo(422);
        assertThat(response.code()).isEqualTo("intake_validation_failed");
        assertThat(fields(response)).contains(
                "rfqNumber", "supplierVatNumber", "currency", "validUntil",
                "lines[0].sku", "lines[0].unitPrice", "lines[0].leadTimeDays", "lines");
        assertThat(messageFor(response, "rfqNumber")).contains("DRAFT", "non accetta offerte");
        assertThat(messageFor(response, "supplierVatNumber")).contains("non è invitato");
        assertThat(messageFor(response, "currency")).contains("EUR");
        assertThat(messageFor(response, "lines[0].sku")).contains("SKU-999", "inesistente");
        assertThat(messageFor(response, "lines")).contains("SKU-002");
        assertThat(count("offer")).as("nessuna offerta scritta").isZero();
        assertThat(count("offer_line")).isZero();
    }

    @Test
    void anRfqThatDoesNotExistAndASupplierThatDoesNotExistAreReported() {
        ApiResponse response = intake(offerBody("RFQ-2026-999999", "IT99999999999", "EUR",
                TODAY.plusDays(30), List.of(line("SKU-001", "12.5000", 7))), documentKey("b3"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(fields(response)).contains("rfqNumber", "supplierVatNumber");
        assertThat(messageFor(response, "rfqNumber")).contains("RFQ-2026-999999");
        assertThat(messageFor(response, "supplierVatNumber")).contains("IT99999999999");
        assertThat(count("offer")).isZero();
    }

    @Test
    void anRfqWhoseDueDateIsPastIsReported() {
        IntakeScenario scenario = scenario("buyer@example.com");
        expireRfq(scenario.rfqId());

        ApiResponse response = intake(validBody(scenario), documentKey("b4"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(fields(response)).contains("rfqNumber");
        assertThat(messageFor(response, "rfqNumber")).contains("scaduta");
        assertThat(count("offer")).isZero();
    }

    @Test
    void aDeactivatedSupplierIsReported() {
        IntakeScenario scenario = scenario("buyer@example.com");
        ApiResponse deactivated = patch("/api/v1/suppliers/" + scenario.supplierId(),
                body(Map.of("active", false)), scenario.buyer());
        assertThat(deactivated.status()).as("disattivazione: %s", deactivated.body()).isEqualTo(200);

        ApiResponse response = intake(validBody(scenario), documentKey("b5"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(messageFor(response, "supplierVatNumber")).contains("disattivato");
        assertThat(count("offer")).isZero();
    }

    @Test
    void aSupplierThatAlreadyHasAnOfferIsReported() {
        IntakeScenario scenario = scenario("buyer@example.com");
        assertThat(createOffer(scenario.buyer(), scenario.rfqId(), scenario.supplierId(),
                TODAY.plusDays(30)).status()).isEqualTo(201);

        ApiResponse response = intake(validBody(scenario), documentKey("b6"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(messageFor(response, "supplierVatNumber")).contains("ha già un'offerta");
        assertThat(count("offer")).as("l'offerta esistente resta l'unica").isEqualTo(1);
    }


    @Test
    void aFieldThatWouldDecideStateOrAmountsIsRejected() {
        IntakeScenario scenario = scenario("buyer@example.com");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("rfqNumber", scenario.rfqNumber());
        payload.put("supplierVatNumber", "IT11111111111");
        payload.put("currency", "EUR");
        payload.put("validUntil", TODAY.plusDays(30).toString());
        payload.put("status", "SUBMITTED");
        payload.put("source", "MANUAL");
        payload.put("offerId", "00000000-0000-0000-0000-000000000000");
        payload.put("subtotal", "1000.00");
        payload.put("totalAmount", "1000.00");
        payload.put("lines", List.of(
                lineWith("SKU-001", "12.5000", 7, Map.of("quantity", 100)),
                line("SKU-002", "8.2500", 5)));

        ApiResponse response = intake(body(payload), documentKey("c1"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(fields(response)).contains("status", "source", "offerId", "subtotal",
                "totalAmount", "lines[0].quantity");
        assertThat(messageFor(response, "status")).contains("server");
        assertThat(count("offer")).isZero();
    }

    @Test
    void aDuplicateSkuIsReported() {
        IntakeScenario scenario = scenario("buyer@example.com");

        ApiResponse response = intake(offerBody(scenario.rfqNumber(), "IT11111111111", "EUR",
                TODAY.plusDays(30),
                List.of(line("SKU-001", "12.5000", 7), line("SKU-001", "12.0000", 7),
                        line("SKU-002", "8.2500", 5))), documentKey("c2"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(messageFor(response, "lines[1].sku")).contains("due volte");
        assertThat(count("offer")).isZero();
    }

    @Test
    void theSameKeyWithTheSameBodyReturnsTheSameOffer() {
        IntakeScenario scenario = scenario("buyer@example.com");
        String key = documentKey("d1");

        ApiResponse created = intake(validBody(scenario), key);
        ApiResponse replay = intake(validBody(scenario), key);

        assertThat(created.status()).isEqualTo(201);
        assertThat(replay.status()).as("ripetizione: %s", replay.body()).isEqualTo(200);
        assertThat(replay.json().get("offerId").asString())
                .isEqualTo(created.json().get("offerId").asString());
        assertThat(replay.json().get("status").asString()).isEqualTo("DRAFT");
        assertThat(replay.json().get("source").asString()).isEqualTo("INTAKE");
        assertThat(replay.json().get("lineCount").asInt()).isEqualTo(2);
        assertThat(count("offer")).as("una sola offerta").isEqualTo(1);
    }

    @Test
    void theSameKeyWithADifferentBodyIsAConflictAndChangesNothing() {
        IntakeScenario scenario = scenario("buyer@example.com");
        String key = documentKey("d2");
        String offerId = intake(validBody(scenario), key).json().get("offerId").asString();

        ApiResponse conflict = intake(offerBody(scenario.rfqNumber(), "IT11111111111", "EUR",
                TODAY.plusDays(30),
                List.of(line("SKU-001", "99.0000", 7), line("SKU-002", "8.2500", 5))), key);

        assertThat(conflict.status()).isEqualTo(409);
        assertThat(conflict.isProblemJson()).isTrue();
        assertThat(conflict.code()).isEqualTo("idempotency_key_reused");
        assertThat(count("offer")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from offer_line
                 where offer_id = cast(? as uuid) and unit_price = 99.0000
                """, Integer.class, offerId)).as("prezzo dell'offerta non sovrascritto").isZero();
    }

    @Test
    void aReplayAfterTheBuyerPresentedTheOfferReportsTheOfferAsItIs() {
        IntakeScenario scenario = scenario("buyer@example.com");
        String key = documentKey("d3");
        String offerId = intake(validBody(scenario), key).json().get("offerId").asString();
        assertThat(post("/api/v1/offers/" + offerId + "/submit", "", scenario.buyer()).status())
                .isEqualTo(200);

        ApiResponse replay = intake(validBody(scenario), key);

        assertThat(replay.status()).isEqualTo(200);
        assertThat(replay.json().get("offerId").asString()).isEqualTo(offerId);
        assertThat(replay.json().get("status").asString())
                .as("lo stato è quello dell'offerta, non una fotografia della creazione")
                .isEqualTo("SUBMITTED");
        assertThat(count("offer")).isEqualTo(1);
    }

    @Test
    void aReplayAfterTheBuyerEditedTheDraftIsAConflict() {
        IntakeScenario scenario = scenario("buyer@example.com");
        String key = documentKey("d4");
        String offerId = intake(validBody(scenario), key).json().get("offerId").asString();
        assertThat(put("/api/v1/offers/" + offerId, body(Map.of("note", "Verificata dal buyer")),
                scenario.buyer()).status()).isEqualTo(200);

        ApiResponse replay = intake(validBody(scenario), key);

        assertThat(replay.status()).isEqualTo(409);
        assertThat(replay.code()).isEqualTo("idempotency_key_reused");
        assertThat(count("offer")).isEqualTo(1);
    }


    // --- scenari e richieste ---

    /** Richiesta inviata e fornitore invitato: è la base di quasi tutti i casi. */
    private record IntakeScenario(String buyer, String supplierId, String rfqId, String rfqNumber) {
    }

    /** Corpo valido per lo scenario: due righe, valuta configurata, validità fra trenta giorni. */
    private String validBody(IntakeScenario scenario) {
        return offerBody(scenario.rfqNumber(), "IT11111111111", "EUR", TODAY.plusDays(30),
                fullLines());
    }

    private IntakeScenario scenario(String buyerEmail) {
        String buyer = buyerToken(buyerEmail);
        String supplierId = createSupplier(buyer, "Officina Alfa S.r.l.", "IT11111111111");
        String first = createProduct(buyer, "SKU-001", "Viti M8 zincate");
        String second = createProduct(buyer, "SKU-002", "Acciaio in barre");
        JsonNode rfq = createSentRfq(buyer, List.of(supplierId),
                List.of(requestedLine(first, "100"), requestedLine(second, "50")));
        return new IntakeScenario(buyer, supplierId, rfq.get("id").asString(),
                rfq.get("number").asString());
    }

    private ApiResponse intake(String jsonBody, String idempotencyKey) {
        ApiResponse response = requestWithHeaders("POST", "/api/v1/intake/offers", jsonBody,
                intakeHeaders(idempotencyKey));
        assertThat(response.status()).as("chiamata di intake: %s", response.body())
                .isNotEqualTo(500);
        return response;
    }

    private Map<String, String> intakeHeaders(String idempotencyKey) {
        Map<String, String> headers = new HashMap<>();
        headers.put("X-Intake-Key", intakeKey);
        if (idempotencyKey != null) {
            headers.put("Idempotency-Key", idempotencyKey);
        }
        return headers;
    }

    private String offerBody(String rfqNumber, String vatNumber, String currency,
                             LocalDate validUntil, List<Map<String, Object>> lines) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("rfqNumber", rfqNumber);
        payload.put("supplierVatNumber", vatNumber);
        payload.put("currency", currency);
        payload.put("validUntil", validUntil == null ? null : validUntil.toString());
        payload.put("lines", lines);
        return body(payload);
    }

    private static List<Map<String, Object>> fullLines() {
        return List.of(line("SKU-001", "12.5000", 7), line("SKU-002", "8.2500", 5));
    }

    private static Map<String, Object> line(String sku, String unitPrice, Integer leadTimeDays) {
        return lineWith(sku, unitPrice, leadTimeDays, Map.of());
    }

    private static Map<String, Object> lineWith(String sku, String unitPrice, Integer leadTimeDays,
                                                Map<String, Object> extra) {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("sku", sku);
        line.put("unitPrice", unitPrice);
        line.put("leadTimeDays", leadTimeDays);
        line.putAll(extra);
        return line;
    }

    /** Chiave di idempotenza in forma di hash SHA-256: 64 caratteri esadecimali. */
    private static String documentKey(String seed) {
        return seed.repeat(64).substring(0, 64);
    }

    /** Riga del confronto per SKU: le righe sono ordinate per nome prodotto, non per codice. */
    private static JsonNode comparisonLineOf(JsonNode comparison, String sku) {
        JsonNode lines = comparison.get("lines");
        for (int index = 0; index < lines.size(); index++) {
            if (sku.equals(lines.get(index).get("sku").asString())) {
                return lines.get(index);
            }
        }
        throw new IllegalStateException("Riga di confronto non trovata per lo SKU " + sku);
    }

    private static List<String> fields(ApiResponse response) {
        List<String> fields = new ArrayList<>();
        JsonNode errors = response.json().get("errors");
        assertThat(errors).as("errors[] presente: %s", response.body()).isNotNull();
        for (int index = 0; index < errors.size(); index++) {
            fields.add(errors.get(index).get("field").asString());
        }
        return fields;
    }

    private static String messageFor(ApiResponse response, String field) {
        JsonNode errors = response.json().get("errors");
        for (int index = 0; index < errors.size(); index++) {
            if (field.equals(errors.get(index).get("field").asString())) {
                return errors.get(index).get("message").asString();
            }
        }
        return "";
    }
}
