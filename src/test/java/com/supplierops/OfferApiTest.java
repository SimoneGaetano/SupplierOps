package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractOfferApiTest;

import tools.jackson.databind.JsonNode;

/**
 * API delle offerte: registrazione per conto del fornitore, composizione delle righe, presentazione
 * e ritiro, con validazioni, errori di stato e calcolo degli importi.
 *
 * <p>I test usano HTTP reale e un database reale: ogni rifiuto è seguito da una lettura che
 * verifica che il documento sia rimasto com'era, perché una transazione che lascia tracce a metà è
 * peggio di un errore.</p>
 */
class OfferApiTest extends AbstractOfferApiTest {

    @Test
    void createReturns201InDraftWithSupplierCurrencyAndValidity() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa Srl", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "12.5")));

        ApiResponse response = createOffer(token, rfq.get("id").asString(), supplierId,
                TODAY.plusDays(30));

        assertThat(response.status()).isEqualTo(201);
        JsonNode json = response.json();
        assertThat(json.get("status").asString()).isEqualTo("DRAFT");
        assertThat(json.get("supplierName").asString()).isEqualTo("Alfa Srl");
        assertThat(json.get("currency").asString()).isEqualTo("EUR");
        assertThat(json.get("validUntil").asString()).isEqualTo(TODAY.plusDays(30).toString());
        assertThat(json.get("expired").asBoolean()).isFalse();
        assertThat(json.get("total").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(json.get("lines")).isEmpty();
        assertThat(response.header("Location")).endsWith("/api/v1/offers/" + json.get("id").asString());

        assertThat(count("offer")).isEqualTo(1);
        UUID buyerId = userRepository.findByEmailIgnoreCase("buyer@example.com").orElseThrow().getId();
        assertThat(jdbcTemplate.queryForObject("select created_by from offer", UUID.class))
                .isEqualTo(buyerId);
    }

    @Test
    void creationRequiresAnInvitedActiveSupplierAndAnOpenRfq() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        String outsiderId = createSupplier(token, "Beta", "IT22222222222");

        // Una richiesta ancora in bozza non ha destinatari e non accetta offerte.
        JsonNode draft = createRfq(token, List.of(requestedLine(productId, "1")),
                List.of(supplierId));
        ApiResponse draftResponse = createOffer(token, draft.get("id").asString(), supplierId, null);
        assertThat(draftResponse.status()).isEqualTo(409);
        assertThat(draftResponse.code()).isEqualTo("rfq_not_accepting_offers");

        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "1")));
        String rfqId = rfq.get("id").asString();

        // Solo i fornitori invitati possono rispondere.
        ApiResponse notInvited = createOffer(token, rfqId, outsiderId, null);
        assertThat(notInvited.status()).isEqualTo(409);
        assertThat(notInvited.code()).isEqualTo("supplier_not_invited");

        // Una risposta per fornitore e per richiesta.
        assertThat(createOffer(token, rfqId, supplierId, null).status()).isEqualTo(201);
        ApiResponse duplicate = createOffer(token, rfqId, supplierId, null);
        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.code()).isEqualTo("offer_already_exists");

        // Un fornitore disattivato non presenta offerte, anche se era stato invitato.
        assertThat(patch("/api/v1/suppliers/" + supplierId, body(Map.of("active", false)), token)
                .status()).isEqualTo(200);
        JsonNode secondRfq = createSentRfq(token, List.of(outsiderId),
                List.of(requestedLine(productId, "2")));
        assertThat(patch("/api/v1/suppliers/" + outsiderId, body(Map.of("active", false)), token)
                .status()).isEqualTo(200);
        ApiResponse inactive = createOffer(token, secondRfq.get("id").asString(), outsiderId, null);
        assertThat(inactive.status()).isEqualTo(409);
        assertThat(inactive.code()).isEqualTo("inactive_supplier");

        assertThat(count("offer")).isEqualTo(1);
    }

    @Test
    void expiredRfqAcceptsNoNewOffers() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "1")));
        String rfqId = rfq.get("id").asString();

        expireRfq(rfqId);

        ApiResponse response = createOffer(token, rfqId, supplierId, null);

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.code()).isEqualTo("rfq_not_accepting_offers");
        assertThat(detailOf(response)).contains("scadenza");
        assertThat(count("offer")).isZero();
        // La richiesta resta inviata: la scadenza non è uno stato.
        assertThat(get("/api/v1/rfqs/" + rfqId, token).json().get("status").asString())
                .isEqualTo("SENT");
    }

    @Test
    void linesAreReplacedOnlyInDraftAndMustBelongToTheSameRfq() {
        String token = buyerToken("buyer@example.com");
        String screwsId = createProduct(token, "SKU-001", "Viti M6");
        String nutsId = createProduct(token, "SKU-002", "Dadi M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId), List.of(
                requestedLine(screwsId, "2"), requestedLine(nutsId, "3")));
        String rfqId = rfq.get("id").asString();

        // Una richiesta diversa serve a verificare che una riga estranea non entri nell'offerta.
        JsonNode otherRfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(screwsId, "1")));
        String foreignLineId = rfqLineIds(otherRfq, token).get(0);

        String offerId = createdOfferId(createOffer(token, rfqId, supplierId, TODAY.plusDays(20)));

        List<Map<String, Object>> lines = new ArrayList<>();
        lines.add(quotedLine(rfqLineId(rfq, "SKU-002", token), "9.5000", 4));
        lines.add(quotedLine(rfqLineId(rfq, "SKU-001", token), "10.0000", 2));
        ApiResponse replaced = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", lines)), token);
        assertThat(replaced.status()).isEqualTo(200);
        assertThat(count("offer_line")).isEqualTo(2);
        // Le righe seguono l'ordine del prodotto, non quello del payload: il JSON è stabile.
        assertThat(texts(replaced.json().get("lines"), "sku"))
                .containsExactly("SKU-002", "SKU-001");
        assertThat(replaced.json().get("lines").get(0).get("quantity").decimalValue())
                .isEqualByComparingTo("3");

        // Riga inesistente, riga di un'altra richiesta, riga ripetuta: tre errori diversi.
        ApiResponse unknown = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of(quotedLine(UUID.randomUUID().toString(), "1", 1)))),
                token);
        ApiResponse foreign = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of(quotedLine(foreignLineId, "1", 1)))), token);
        ApiResponse duplicated = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of(
                        quotedLine(rfqLineId(rfq, "SKU-001", token), "1", 1),
                        quotedLine(rfqLineId(rfq, "SKU-001", token), "2", 1)))), token);

        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("not_found");
        assertThat(foreign.status()).isEqualTo(400);
        assertThat(foreign.code()).isEqualTo("validation_failed");
        assertThat(duplicated.status()).isEqualTo(409);
        assertThat(duplicated.code()).isEqualTo("duplicate_offer_line");

        // Un payload rifiutato non deve aver toccato le righe esistenti.
        JsonNode detail = get("/api/v1/offers/" + offerId, token).json();
        assertThat(texts(detail.get("lines"), "sku")).containsExactly("SKU-002", "SKU-001");
    }

    @Test
    void lineValidationReportsTheOffendingField() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "1")));
        String rfqId = rfq.get("id").asString();
        String lineId = rfqLineIds(rfq, token).get(0);
        String offerId = createdOfferId(createOffer(token, rfqId, supplierId, null));

        ApiResponse zeroPrice = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of(quotedLine(lineId, "0", 1)))), token);
        ApiResponse negativeLeadTime = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of(quotedLine(lineId, "1", -1)))), token);

        assertThat(zeroPrice.status()).isEqualTo(400);
        assertThat(zeroPrice.code()).isEqualTo("validation_failed");
        assertThat(errorFields(zeroPrice)).contains("lines[0].unitPrice");
        assertThat(negativeLeadTime.status()).isEqualTo(400);
        assertThat(errorFields(negativeLeadTime)).contains("lines[0].leadTimeDays");
        assertThat(count("offer_line")).isZero();
    }

    @Test
    void submitRequiresFullCoverageValidityAndAnOpenRfq() {
        String token = buyerToken("buyer@example.com");
        String screwsId = createProduct(token, "SKU-001", "Viti M6");
        String nutsId = createProduct(token, "SKU-002", "Dadi M6");
        String alfaId = createSupplier(token, "Alfa", "IT11111111111");
        String betaId = createSupplier(token, "Beta", "IT22222222222");
        String gammaId = createSupplier(token, "Gamma", "IT33333333333");
        JsonNode rfq = createSentRfq(token, List.of(alfaId, betaId, gammaId), List.of(
                requestedLine(screwsId, "1"), requestedLine(nutsId, "1")));
        String rfqId = rfq.get("id").asString();
        List<Map<String, Object>> allLines = new ArrayList<>();
        for (String lineId : rfqLineIds(rfq, token)) {
            allLines.add(quotedLine(lineId, "5.0000", 1));
        }

        // Offerta che quota una riga sola: incompleta, e lo stato resta DRAFT.
        String partialId = createdOfferId(createOffer(token, rfqId, alfaId, TODAY.plusDays(10)));
        assertThat(put("/api/v1/offers/" + partialId + "/lines", body(Map.of("lines",
                List.of(quotedLine(rfqLineId(rfq, "SKU-001", token), "5.0000", 1)))), token)
                .status()).isEqualTo(200);
        ApiResponse incomplete = post("/api/v1/offers/" + partialId + "/submit", "", token);
        assertThat(incomplete.status()).isEqualTo(409);
        assertThat(incomplete.code()).isEqualTo("offer_incomplete");
        assertThat(detailOf(incomplete)).contains("SKU-002");
        assertThat(get("/api/v1/offers/" + partialId, token).json().get("status").asString())
                .isEqualTo("DRAFT");

        // Offerta completa ma senza validità dichiarata: non è presentabile.
        String noValidityId = createdOfferId(createOffer(token, rfqId, betaId, null));
        assertThat(put("/api/v1/offers/" + noValidityId + "/lines",
                body(Map.of("lines", allLines)), token).status()).isEqualTo(200);
        ApiResponse noValidity = post("/api/v1/offers/" + noValidityId + "/submit", "", token);
        assertThat(noValidity.status()).isEqualTo(409);
        assertThat(noValidity.code()).isEqualTo("offer_incomplete");
        assertThat(detailOf(noValidity)).contains("validità");

        // Validità dichiarata ma già passata: l'offerta non si presenta.
        String expiredId = createdOfferId(createOffer(token, rfqId, gammaId, TODAY.minusDays(1)));
        assertThat(put("/api/v1/offers/" + expiredId + "/lines",
                body(Map.of("lines", allLines)), token).status()).isEqualTo(200);
        ApiResponse expired = post("/api/v1/offers/" + expiredId + "/submit", "", token);
        assertThat(expired.status()).isEqualTo(409);
        assertThat(expired.code()).isEqualTo("offer_expired");

        // Vale la scadenza della richiesta: dopo la data non arrivano più presentazioni.
        expireRfq(rfqId);
        ApiResponse closedByDate = post("/api/v1/offers/" + noValidityId + "/submit", "", token);
        assertThat(closedByDate.status()).isEqualTo(409);
        assertThat(closedByDate.code()).isEqualTo("rfq_not_accepting_offers");
        assertThat(get("/api/v1/offers/" + expiredId, token).json().get("status").asString())
                .isEqualTo("DRAFT");
    }

    @Test
    void submittedOfferCannotBeEditedButCanBeWithdrawn() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "4")));
        String rfqId = rfq.get("id").asString();
        String lineId = rfqLineIds(rfq, token).get(0);

        String offerId = createdOfferId(createOffer(token, rfqId, supplierId, TODAY.plusDays(10)));
        assertThat(put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of(quotedLine(lineId, "2.5000", 3)))), token)
                .status()).isEqualTo(200);

        ApiResponse submitted = post("/api/v1/offers/" + offerId + "/submit", "", token);
        assertThat(submitted.status()).isEqualTo(200);
        assertThat(submitted.json().get("status").asString()).isEqualTo("SUBMITTED");
        assertThat(submitted.json().get("submittedAt").asString()).isNotBlank();

        // Dopo la presentazione il documento è una dichiarazione: righe, validità e nota si fermano.
        ApiResponse lines = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of())), token);
        ApiResponse header = put("/api/v1/offers/" + offerId,
                body(Map.of("validUntil", TODAY.plusDays(60).toString())), token);
        ApiResponse again = post("/api/v1/offers/" + offerId + "/submit", "", token);
        assertThat(lines.status()).isEqualTo(409);
        assertThat(lines.code()).isEqualTo("offer_not_editable");
        assertThat(header.status()).isEqualTo(409);
        assertThat(header.code()).isEqualTo("offer_not_editable");
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("invalid_state_transition");
        assertThat(get("/api/v1/offers/" + offerId, token).json().get("lines")).hasSize(1);

        // Il ritiro è l'alternativa: il documento resta, con il proprio esito.
        ApiResponse withdrawn = post("/api/v1/offers/" + offerId + "/withdraw", "", token);
        assertThat(withdrawn.status()).isEqualTo(200);
        assertThat(withdrawn.json().get("status").asString()).isEqualTo("WITHDRAWN");
        assertThat(withdrawn.json().get("withdrawnAt").asString()).isNotBlank();
        ApiResponse withdrawAgain = post("/api/v1/offers/" + offerId + "/withdraw", "", token);
        assertThat(withdrawAgain.status()).isEqualTo(409);
        assertThat(withdrawAgain.code()).isEqualTo("invalid_state_transition");
    }

    @Test
    void totalsComeFromFourDecimalPricesAndQuantitiesFromTheRfq() {
        String token = buyerToken("buyer@example.com");
        String screwsId = createProduct(token, "SKU-001", "Viti M6");
        String shimsId = createProduct(token, "SKU-002", "Spessori");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId), List.of(
                requestedLine(screwsId, "3.3333"), requestedLine(shimsId, "1")));
        String rfqId = rfq.get("id").asString();

        String offerId = createdOfferId(createOffer(token, rfqId, supplierId, TODAY.plusDays(15)));

        // Quantità e totale nel payload non esistono nel contratto: vengono ignorati.
        Map<String, Object> screws = quotedLine(rfqLineId(rfq, "SKU-001", token), "12.3456", 2);
        screws.put("quantity", new java.math.BigDecimal("1000"));
        screws.put("lineTotal", new java.math.BigDecimal("999999"));
        Map<String, Object> shims = quotedLine(rfqLineId(rfq, "SKU-002", token), "0.0050", 0);

        ApiResponse withLines = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of(screws, shims))), token);
        assertThat(withLines.status()).isEqualTo(200);

        // 12.3456 × 3.3333 = 41.15158848 → 41.15; 0.0050 × 1 = 0.01 (HALF_UP); totale 41.16.
        // Le righe sono ordinate per nome del prodotto: Spessori (SKU-002) prima di Viti M6.
        assertThat(withLines.json().get("total").decimalValue()).isEqualByComparingTo("41.16");
        JsonNode detailLines = withLines.json().get("lines");
        assertThat(texts(detailLines, "sku")).containsExactly("SKU-002", "SKU-001");
        assertThat(detailLines.get(0).get("lineTotal").decimalValue()).isEqualByComparingTo("0.01");
        assertThat(detailLines.get(0).get("quantity").decimalValue()).isEqualByComparingTo("1");
        assertThat(detailLines.get(1).get("lineTotal").decimalValue()).isEqualByComparingTo("41.15");
        assertThat(detailLines.get(1).get("quantity").decimalValue()).isEqualByComparingTo("3.3333");
        assertThat(detailLines.get(1).get("unitPrice").decimalValue()).isEqualByComparingTo("12.3456");

        assertThat(post("/api/v1/offers/" + offerId + "/submit", "", token).status()).isEqualTo(200);

        // Dettaglio, lista e confronto devono dire lo stesso numero.
        assertThat(get("/api/v1/offers/" + offerId, token).json().get("total").decimalValue())
                .isEqualByComparingTo("41.16");
        assertThat(get("/api/v1/rfqs/" + rfqId + "/offers", token).json().get(0).get("total")
                .decimalValue()).isEqualByComparingTo("41.16");
        JsonNode comparison = get("/api/v1/rfqs/" + rfqId + "/offers/comparison", token).json();
        assertThat(comparison.get("offers").get(0).get("total").decimalValue())
                .isEqualByComparingTo("41.16");
        assertThat(comparison.get("lines").get(1).get("quotes").get(0).get("lineTotal")
                .decimalValue()).isEqualByComparingTo("41.15");
    }

    private List<String> errorFields(ApiResponse response) {
        List<String> fields = new ArrayList<>();
        JsonNode errors = response.json().get("errors");
        for (int index = 0; index < errors.size(); index++) {
            fields.add(errors.get(index).get("field").asString());
        }
        return fields;
    }
}
