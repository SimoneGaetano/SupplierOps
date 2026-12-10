package com.supplierops.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * Base dei test API sugli ordini: scenari pronti costruiti con le API reali.
 *
 * <p>Un ordine esiste solo se qualcuno ha selezionato un'offerta, quindi lo scenario parte da lì:
 * prodotto, fornitore, richiesta inviata, offerta presentata e selezione. Il percorso è quello di un
 * flusso vero, non un insert diretto: così il test verifica anche che il confine fra moduli
 * (offerta → ordine) funzioni davvero.</p>
 */
public abstract class AbstractOrderApiTest extends AbstractOfferApiTest {

    protected String pmToken(String email) {
        return loginAs(email, UserRole.PROCUREMENT_MANAGER);
    }

    /** Identificativi di uno scenario completo: la richiesta aggiudicata e la sua offerta vincente. */
    protected record OrderScenario(String rfqId, String rfqNumber, String offerId, String productId,
                                   String supplierId) {
    }

    /**
     * Prodotto, fornitore, richiesta inviata, offerta presentata e selezionata.
     *
     * @param token attore che crea lo scenario (di solito il buyer)
     * @param sku SKU del prodotto
     * @param productName nome del prodotto, copiato nello snapshot
     * @param supplierName ragione sociale del fornitore
     * @param vatNumber partita IVA unica del fornitore
     * @param quantity quantità richiesta nella riga della RFQ
     * @param unitPrice prezzo unitario dichiarato nell'offerta
     */
    protected OrderScenario selectedOffer(String token, String sku, String productName,
                                          String supplierName, String vatNumber,
                                          String quantity, String unitPrice) {
        String productId = createProduct(token, sku, productName);
        String supplierId = createSupplier(token, supplierName, vatNumber);
        JsonNode rfq = createSentRfq(token, List.of(supplierId),
                List.of(requestedLine(productId, quantity)));
        String offerId = submittedOffer(token, rfq, supplierId, unitPrice, 3);
        ApiResponse selection = post("/api/v1/rfqs/" + rfq.get("id").asString() + "/selection",
                body(Map.of("offerId", offerId)), token);
        if (selection.status() != 200) {
            throw new IllegalStateException("Selezione fallita: " + selection.body());
        }
        return new OrderScenario(rfq.get("id").asString(), rfq.get("number").asString(), offerId,
                productId, supplierId);
    }

    /** Creazione dell'ordine dall'offerta selezionata. */
    protected ApiResponse createOrder(String token, String offerId) {
        return post("/api/v1/orders", body(Map.of("offerId", offerId)), token);
    }

    /** Identificativo di un ordine appena creato: lo status viene verificato prima del corpo. */
    protected String createdOrderId(ApiResponse response) {
        assertThat(response.status())
                .as("creazione ordine non riuscita: %s", response.body())
                .isEqualTo(201);
        return response.json().get("id").asString();
    }

    /** Ordine creato da uno scenario: la creazione deve riuscire, altrimenti il test è ambiguo. */
    protected String createOrder(String token, OrderScenario scenario) {
        return createdOrderId(createOrder(token, scenario.offerId()));
    }

    /** Azione sul ciclo di vita dell'ordine: {@code submit}, {@code approve}, {@code cancel}. */
    protected ApiResponse action(String token, String orderId, String action) {
        return post("/api/v1/orders/" + orderId + "/" + action, "", token);
    }

    /** Dettaglio dell'ordine, con lo status verificato prima di leggere il corpo. */
    protected JsonNode orderDetail(String token, String orderId) {
        ApiResponse response = get("/api/v1/orders/" + orderId, token);
        assertThat(response.status())
                .as("dettaglio ordine non riuscito: %s", response.body())
                .isEqualTo(200);
        return response.json();
    }

    protected int ordersInStatus(String status) {
        return jdbcTemplate.queryForObject(
                "select count(*) from purchase_order where status = ?", Integer.class, status);
    }
}
