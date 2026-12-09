package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractOfferApiTest;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * Lettura delle offerte: elenco, dettaglio, confronto, ambito dei record e ruoli.
 *
 * <p>Il confronto è la parte con più vincoli di forma: matrice per riga della richiesta, quantità
 * presa dalla richiesta, ordine per fornitore e nessuna classifica. Il test lo verifica sui dati,
 * non solo sui codici di risposta.</p>
 */
class OfferAccessApiTest extends AbstractOfferApiTest {

    @Test
    void listIsLightWhileDetailIncludesLinesAndTheRfqNumber() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa Srl", "IT11111111111");
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, "5")));
        String rfqId = rfq.get("id").asString();
        String offerId = submittedOffer(token, rfq, supplierId, "2.0000", 4);

        JsonNode listItem = get("/api/v1/rfqs/" + rfqId + "/offers", token).json().get(0);
        JsonNode detail = get("/api/v1/offers/" + offerId, token).json();

        assertThat(listItem.get("supplierName").asString()).isEqualTo("Alfa Srl");
        assertThat(listItem.get("status").asString()).isEqualTo("SUBMITTED");
        assertThat(listItem.get("currency").asString()).isEqualTo("EUR");
        assertThat(listItem.get("total").decimalValue()).isEqualByComparingTo("10.00");
        assertThat(listItem.get("validUntil").asString()).isEqualTo(TODAY.plusDays(30).toString());
        assertThat(listItem.has("lines")).isFalse();

        assertThat(detail.get("rfqNumber").asString()).isEqualTo(rfq.get("number").asString());
        assertThat(detail.get("lines")).hasSize(1);
        assertThat(detail.get("lines").get(0).get("sku").asString()).isEqualTo("SKU-001");
        assertThat(detail.get("lines").get(0).get("quantity").decimalValue())
                .isEqualByComparingTo("5");
        assertThat(detail.get("lines").get(0).get("leadTimeDays").asInt()).isEqualTo(4);
    }

    @Test
    void comparisonIsAMatrixOfRfqLinesOrderedBySupplierWithoutRanking() {
        String token = buyerToken("buyer@example.com");
        String screwsId = createProduct(token, "SKU-001", "Viti M6");
        String shimsId = createProduct(token, "SKU-002", "Spessori");
        String gammaId = createSupplier(token, "Gamma", "IT33333333333");
        String deltaId = createSupplier(token, "Delta", "IT44444444444");
        String alfaId = createSupplier(token, "Alfa", "IT11111111111");
        String betaId = createSupplier(token, "Beta", "IT22222222222");
        JsonNode rfq = createSentRfq(token, List.of(gammaId, deltaId, alfaId, betaId), List.of(
                requestedLine(screwsId, "2"), requestedLine(shimsId, "3")));
        String rfqId = rfq.get("id").asString();

        submittedOffer(token, rfq, betaId, "10.0000", 5);
        submittedOffer(token, rfq, alfaId, "12.0000", 2);
        // Una bozza e un'offerta ritirata non sono dichiarazioni: restano fuori dal confronto.
        String draftId = createOffer(token, rfqId, gammaId, TODAY.plusDays(10))
                .json().get("id").asString();
        assertThat(put("/api/v1/offers/" + draftId + "/lines", body(Map.of("lines", List.of(
                quotedLine(rfqLineId(rfq, "SKU-001", token), "1.0000", 1),
                quotedLine(rfqLineId(rfq, "SKU-002", token), "1.0000", 1)))), token)
                .status()).isEqualTo(200);
        String withdrawnId = submittedOffer(token, rfq, deltaId, "9.0000", 1);
        assertThat(post("/api/v1/offers/" + withdrawnId + "/withdraw", "", token).status())
                .isEqualTo(200);

        JsonNode comparison = get("/api/v1/rfqs/" + rfqId + "/offers/comparison", token).json();

        assertThat(comparison.get("rfqNumber").asString()).isEqualTo(rfq.get("number").asString());
        assertThat(comparison.get("currency").asString()).isEqualTo("EUR");
        // Ordine neutro: per nome del fornitore, non per prezzo.
        assertThat(texts(comparison.get("offers"), "supplierName")).containsExactly("Alfa", "Beta");
        assertThat(texts(comparison.get("offers"), "status"))
                .containsExactly("SUBMITTED", "SUBMITTED");
        assertThat(comparison.get("offers").get(0).get("total").decimalValue())
                .isEqualByComparingTo("60.00");
        assertThat(comparison.get("offers").get(1).get("total").decimalValue())
                .isEqualByComparingTo("50.00");
        // Nessun campo di classifica: il documento espone fatti, non una graduatoria.
        assertThat(comparison.get("offers").get(0).has("rank")).isFalse();
        assertThat(comparison.get("offers").get(0).has("best")).isFalse();

        // Righe della richiesta, ordinate per prodotto, con la quantità della richiesta.
        assertThat(texts(comparison.get("lines"), "sku")).containsExactly("SKU-002", "SKU-001");
        JsonNode shims = comparison.get("lines").get(0);
        assertThat(shims.get("quantity").decimalValue()).isEqualByComparingTo("3");
        assertThat(shims.get("quotes")).hasSize(2);
        assertThat(shims.get("quotes").get(0).get("offerId").asString())
                .isEqualTo(comparison.get("offers").get(0).get("offerId").asString());
        assertThat(shims.get("quotes").get(0).get("unitPrice").decimalValue())
                .isEqualByComparingTo("12.0000");
        assertThat(shims.get("quotes").get(1).get("leadTimeDays").asInt()).isEqualTo(5);
        assertThat(shims.get("quotes").get(1).get("lineTotal").decimalValue())
                .isEqualByComparingTo("30.00");
    }

    @Test
    void buyerSeesOnlyTheOffersOfOwnRfqs() {
        String firstBuyer = buyerToken("buyer.one@example.com");
        String productId = createProduct(firstBuyer, "SKU-001", "Viti M6");
        String supplierId = createSupplier(firstBuyer, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(firstBuyer, List.of(supplierId),
                List.of(requestedLine(productId, "1")));
        String rfqId = rfq.get("id").asString();
        String offerId = submittedOffer(firstBuyer, rfq, supplierId, "5.0000", 1);

        String secondBuyer = loginAs("buyer.two@example.com", UserRole.BUYER);

        // Fuori ambito la risposta è 404 su ogni rotta, anche sull'offerta: non 403.
        assertThat(get("/api/v1/offers/" + offerId, secondBuyer).status()).isEqualTo(404);
        assertThat(get("/api/v1/rfqs/" + rfqId + "/offers", secondBuyer).status()).isEqualTo(404);
        assertThat(get("/api/v1/rfqs/" + rfqId + "/offers/comparison", secondBuyer).status())
                .isEqualTo(404);
        assertThat(createOffer(secondBuyer, rfqId, supplierId, null).status()).isEqualTo(404);
        assertThat(put("/api/v1/offers/" + offerId,
                body(Map.of("note", "tentativo")), secondBuyer).status()).isEqualTo(404);
        assertThat(put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", List.of())), secondBuyer).status()).isEqualTo(404);
        assertThat(post("/api/v1/offers/" + offerId + "/submit", "", secondBuyer).status())
                .isEqualTo(404);
        assertThat(post("/api/v1/offers/" + offerId + "/withdraw", "", secondBuyer).status())
                .isEqualTo(404);
        assertThat(post("/api/v1/rfqs/" + rfqId + "/selection",
                body(Map.of("offerId", offerId)), secondBuyer).status()).isEqualTo(404);

        // Nulla è cambiato: la richiesta è ancora inviata e l'offerta ancora presentata.
        assertThat(get("/api/v1/rfqs/" + rfqId, firstBuyer).json().get("status").asString())
                .isEqualTo("SENT");
        assertThat(get("/api/v1/offers/" + offerId, firstBuyer).json().get("status").asString())
                .isEqualTo("SUBMITTED");

        // Il procurement manager vede tutto.
        String manager = loginAs("pm@example.com", UserRole.PROCUREMENT_MANAGER);
        assertThat(get("/api/v1/rfqs/" + rfqId + "/offers", manager).status()).isEqualTo(200);
        assertThat(get("/api/v1/offers/" + offerId, manager).status()).isEqualTo(200);
    }

    @Test
    void viewerAndAdminReadOffersButCannotWriteOrSelect() {
        String buyer = buyerToken("buyer@example.com");
        String productId = createProduct(buyer, "SKU-001", "Viti M6");
        String supplierId = createSupplier(buyer, "Alfa", "IT11111111111");
        JsonNode rfq = createSentRfq(buyer, List.of(supplierId),
                List.of(requestedLine(productId, "1")));
        String rfqId = rfq.get("id").asString();
        String offerId = submittedOffer(buyer, rfq, supplierId, "5.0000", 1);

        for (String role : List.of("viewer", "admin")) {
            String token = loginAs(role + "@example.com",
                    role.equals("viewer") ? UserRole.VIEWER : UserRole.ADMIN);

            assertThat(get("/api/v1/rfqs/" + rfqId + "/offers", token).status()).isEqualTo(200);
            assertThat(get("/api/v1/rfqs/" + rfqId + "/offers/comparison", token).status())
                    .isEqualTo(200);
            assertThat(get("/api/v1/offers/" + offerId, token).status()).isEqualTo(200);

            assertThat(createOffer(token, rfqId, supplierId, null).status()).isEqualTo(403);
            assertThat(put("/api/v1/offers/" + offerId,
                    body(Map.of("note", "x")), token).status()).isEqualTo(403);
            assertThat(put("/api/v1/offers/" + offerId + "/lines",
                    body(Map.of("lines", List.of())), token).status()).isEqualTo(403);
            assertThat(post("/api/v1/offers/" + offerId + "/submit", "", token).status())
                    .isEqualTo(403);
            assertThat(post("/api/v1/offers/" + offerId + "/withdraw", "", token).status())
                    .isEqualTo(403);
            assertThat(post("/api/v1/rfqs/" + rfqId + "/selection",
                    body(Map.of("offerId", offerId)), token).status()).isEqualTo(403);
        }

        // Nessuna delle richieste rifiutate ha lasciato tracce.
        assertThat(get("/api/v1/rfqs/" + rfqId, buyer).json().get("status").asString())
                .isEqualTo("SENT");
        assertThat(get("/api/v1/offers/" + offerId, buyer).json().get("status").asString())
                .isEqualTo("SUBMITTED");
    }

    @Test
    void unknownOrAnonymousRequestsAreRejected() {
        String token = buyerToken("buyer@example.com");

        ApiResponse unknownOffer = get("/api/v1/offers/" + UUID.randomUUID(), token);
        ApiResponse unknownRfq = get("/api/v1/rfqs/" + UUID.randomUUID() + "/offers", token);
        ApiResponse anonymous = get("/api/v1/offers/" + UUID.randomUUID(), null);
        ApiResponse anonymousCreate = post("/api/v1/rfqs/" + UUID.randomUUID() + "/offers",
                "{}", null);

        assertThat(unknownOffer.status()).isEqualTo(404);
        assertThat(unknownOffer.code()).isEqualTo("not_found");
        assertThat(unknownRfq.status()).isEqualTo(404);
        assertThat(anonymous.status()).isEqualTo(401);
        assertThat(anonymous.isProblemJson()).isTrue();
        assertThat(anonymous.code()).isEqualTo("unauthorized");
        assertThat(anonymousCreate.status()).isEqualTo(401);
    }
}
