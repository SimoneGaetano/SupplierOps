package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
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
 * API delle richieste di offerta: elenco, ricerca, filtri, forma della risposta, ambito dei record
 * e autorizzazione per ruolo.
 *
 * <p>Il punto più delicato è l'ambito: il buyer operativo lavora solo sui documenti che ha creato
 * e riceve un 404 — non un 403 — per quelli di un altro utente, così non scopre cosa esiste fuori
 * dal suo perimetro. Procurement manager, amministratore e viewer hanno visibilità completa; la
 * scrittura resta riservata a chi gestisce il procurement.</p>
 */
class RfqAccessApiTest extends AbstractApiIntegrationTest {

    private static final LocalDate TODAY = LocalDate.now();

    private String buyerToken(String email) {
        return loginAs(email, UserRole.BUYER);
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

    private String createRfq(String token, String title, LocalDate dueDate, String productId,
                             List<String> supplierIds) {
        Map<String, Object> line = new HashMap<>();
        line.put("productId", productId);
        line.put("quantity", new BigDecimal("1"));

        Map<String, Object> payload = new HashMap<>();
        payload.put("title", title);
        if (dueDate != null) {
            payload.put("dueDate", dueDate.toString());
        }
        payload.put("lines", List.of(line));
        payload.put("suppliers", supplierIds);

        ApiResponse response = post("/api/v1/rfqs", body(payload), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione RFQ fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    @Test
    void listSupportsSearchStatusFilterSortingAndPaginationContract() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        String first = createRfq(token, "Viti per officina", TODAY.plusDays(3), productId,
                List.of(supplierId));
        createRfq(token, "Dadi per magazzino", TODAY.plusDays(9), productId, List.of(supplierId));
        String third = createRfq(token, "Sconto 50% su viti", TODAY.plusDays(5), productId,
                List.of(supplierId));
        assertThat(post("/api/v1/rfqs/" + third + "/send", "", token).status()).isEqualTo(200);
        assertThat(post("/api/v1/rfqs/" + third + "/close", "", token).status()).isEqualTo(200);

        // Contratto della pagina: indice 0-based, dimensione richiesta, totali coerenti.
        JsonNode page = get("/api/v1/rfqs", token).json();
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("size").asInt()).isEqualTo(20);
        assertThat(page.get("totalElements").asLong()).isEqualTo(3);
        assertThat(page.get("totalPages").asInt()).isEqualTo(1);

        // L'ordinamento predefinito è createdAt,desc: le date non crescono.
        JsonNode content = page.get("content");
        assertThat(Instant.parse(content.get(0).get("createdAt").asString()))
                .isAfterOrEqualTo(Instant.parse(content.get(1).get("createdAt").asString()));

        assertThat(titles(get("/api/v1/rfqs?status=CLOSED", token).json()))
                .containsExactly("Sconto 50% su viti");
        assertThat(titles(get("/api/v1/rfqs?status=DRAFT", token).json()))
                .containsExactlyInAnyOrder("Viti per officina", "Dadi per magazzino");

        // Ricerca sul titolo e sul numero leggibile.
        assertThat(titles(get("/api/v1/rfqs?q=dadi", token).json()))
                .containsExactly("Dadi per magazzino");
        String number = get("/api/v1/rfqs/" + first, token).json().get("number").asString();
        assertThat(titles(get("/api/v1/rfqs?q=" + number, token).json()))
                .containsExactly("Viti per officina");

        // Ordinamenti ammessi.
        assertThat(titles(get("/api/v1/rfqs?sort=title,asc", token).json()))
                .containsExactly("Dadi per magazzino", "Sconto 50% su viti", "Viti per officina");
        assertThat(get("/api/v1/rfqs?sort=number,desc", token).status()).isEqualTo(200);
        assertThat(get("/api/v1/rfqs?sort=dueDate,asc&size=2", token).json().get("totalPages").asInt())
                .isEqualTo(2);

        ApiResponse unknownSort = get("/api/v1/rfqs?sort=createdBy,asc", token);
        ApiResponse tooLarge = get("/api/v1/rfqs?size=101", token);
        ApiResponse badStatus = get("/api/v1/rfqs?status=PENDING", token);
        assertThat(unknownSort.status()).isEqualTo(400);
        assertThat(tooLarge.status()).isEqualTo(400);
        assertThat(badStatus.status()).isEqualTo(400);
        assertThat(badStatus.code()).isEqualTo("validation_failed");
    }

    @Test
    void listIsLightWhileDetailIncludesLinesAndSuppliers() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");
        String rfqId = createRfq(token, "Viti per officina", TODAY.plusDays(3), productId,
                List.of(supplierId));

        JsonNode listItem = get("/api/v1/rfqs", token).json().get("content").get(0);
        JsonNode detail = get("/api/v1/rfqs/" + rfqId, token).json();

        assertThat(listItem.has("lines")).isFalse();
        assertThat(listItem.has("suppliers")).isFalse();
        assertThat(detail.get("lines")).hasSize(1);
        assertThat(detail.get("lines").get(0).get("sku").asString()).isEqualTo("SKU-001");
        assertThat(detail.get("lines").get(0).get("productName").asString()).isEqualTo("Viti M6");
        assertThat(detail.get("suppliers")).hasSize(1);
        assertThat(detail.get("suppliers").get(0).get("supplierName").asString()).isEqualTo("Alfa");
    }

    @Test
    void searchTreatsPercentAndUnderscoreAsLiteralText() {
        String token = buyerToken("buyer@example.com");
        String productId = createProduct(token, "SKU-001", "Viti M6");
        String supplierId = createSupplier(token, "Alfa", "IT11111111111");

        createRfq(token, "Sconto 50% su viti", TODAY.plusDays(3), productId, List.of(supplierId));
        createRfq(token, "Sconto 50X su viti", TODAY.plusDays(3), productId, List.of(supplierId));
        createRfq(token, "Lotto AB_C", TODAY.plusDays(3), productId, List.of(supplierId));
        createRfq(token, "Lotto ABXC", TODAY.plusDays(3), productId, List.of(supplierId));

        // %25 è il carattere % codificato: senza escaping la ricerca troverebbe anche "50X".
        assertThat(titles(get("/api/v1/rfqs?q=50%25", token).json()))
                .containsExactly("Sconto 50% su viti");
        assertThat(titles(get("/api/v1/rfqs?q=ab_c", token).json()))
                .containsExactly("Lotto AB_C");
    }

    @Test
    void buyerSeesAndModifiesOnlyOwnRfqsWhileManagerSeesAll() {
        String firstBuyer = buyerToken("buyer.one@example.com");
        String productId = createProduct(firstBuyer, "SKU-001", "Viti M6");
        String supplierId = createSupplier(firstBuyer, "Alfa", "IT11111111111");
        String rfqId = createRfq(firstBuyer, "Solo del primo buyer", TODAY.plusDays(3), productId,
                List.of(supplierId));

        String secondBuyer = loginAs("buyer.two@example.com", UserRole.BUYER);
        String manager = loginAs("pm@example.com", UserRole.PROCUREMENT_MANAGER);

        // Il secondo buyer non vede nulla e riceve 404 su ogni operazione: non 403.
        assertThat(get("/api/v1/rfqs", secondBuyer).json().get("totalElements").asLong()).isZero();
        ApiResponse detail = get("/api/v1/rfqs/" + rfqId, secondBuyer);
        ApiResponse lines = put("/api/v1/rfqs/" + rfqId + "/lines",
                body(Map.of("lines", List.of())), secondBuyer);
        ApiResponse cancel = post("/api/v1/rfqs/" + rfqId + "/cancel", "", secondBuyer);
        assertThat(detail.status()).isEqualTo(404);
        assertThat(detail.code()).isEqualTo("not_found");
        assertThat(lines.status()).isEqualTo(404);
        assertThat(cancel.status()).isEqualTo(404);

        // Il primo buyer continua a vedere il documento, che non è stato toccato.
        assertThat(get("/api/v1/rfqs", firstBuyer).json().get("totalElements").asLong()).isEqualTo(1);
        assertThat(get("/api/v1/rfqs/" + rfqId, firstBuyer).json().get("lines")).hasSize(1);

        // Il procurement manager vede tutto e può comporre la bozza altrui.
        assertThat(get("/api/v1/rfqs", manager).json().get("totalElements").asLong()).isEqualTo(1);
        assertThat(get("/api/v1/rfqs/" + rfqId, manager).status()).isEqualTo(200);
        assertThat(put("/api/v1/rfqs/" + rfqId + "/lines",
                body(Map.of("lines", List.of())), manager).status()).isEqualTo(200);
    }

    @Test
    void viewerAndAdminReadEverythingButCannotWrite() {
        String buyer = buyerToken("buyer@example.com");
        String productId = createProduct(buyer, "SKU-001", "Viti M6");
        String supplierId = createSupplier(buyer, "Alfa", "IT11111111111");
        String rfqId = createRfq(buyer, "Viti per officina", TODAY.plusDays(3), productId,
                List.of(supplierId));

        String viewer = loginAs("viewer@example.com", UserRole.VIEWER);
        String admin = loginAs("admin@example.com", UserRole.ADMIN);
        String payload = body(Map.of(
                "title", "Nuova richiesta",
                "dueDate", TODAY.plusDays(4).toString(),
                "lines", List.of(Map.of("productId", productId, "quantity", new BigDecimal("1"))),
                "suppliers", List.of(supplierId)));

        for (String readOnly : List.of(viewer, admin)) {
            assertThat(get("/api/v1/rfqs", readOnly).status()).isEqualTo(200);
            assertThat(get("/api/v1/rfqs/" + rfqId, readOnly).status()).isEqualTo(200);
        }

        assertThat(post("/api/v1/rfqs", payload, viewer).status()).isEqualTo(403);
        assertThat(post("/api/v1/rfqs", payload, admin).status()).isEqualTo(403);
        assertThat(put("/api/v1/rfqs/" + rfqId + "/lines",
                body(Map.of("lines", List.of())), viewer).status()).isEqualTo(403);
        assertThat(post("/api/v1/rfqs/" + rfqId + "/cancel", "", viewer).status()).isEqualTo(403);
        assertThat(post("/api/v1/rfqs/" + rfqId + "/cancel", "", admin).status()).isEqualTo(403);

        assertThat(get("/api/v1/rfqs/" + rfqId, buyer).json().get("status").asString())
                .isEqualTo("DRAFT");
    }

    @Test
    void unknownOrAnonymousRequestsAreRejected() {
        String token = buyerToken("buyer@example.com");

        ApiResponse unknown = get("/api/v1/rfqs/" + UUID.randomUUID(), token);
        ApiResponse anonymous = get("/api/v1/rfqs", null);
        ApiResponse anonymousCreate = post("/api/v1/rfqs", "{}", null);

        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("not_found");
        assertThat(anonymous.status()).isEqualTo(401);
        assertThat(anonymous.isProblemJson()).isTrue();
        assertThat(anonymous.code()).isEqualTo("unauthorized");
        assertThat(anonymousCreate.status()).isEqualTo(401);
    }

    private List<String> titles(JsonNode page) {
        List<String> titles = new ArrayList<>();
        JsonNode content = page.get("content");
        for (int i = 0; i < content.size(); i++) {
            titles.add(content.get(i).get("title").asString());
        }
        return titles;
    }
}
