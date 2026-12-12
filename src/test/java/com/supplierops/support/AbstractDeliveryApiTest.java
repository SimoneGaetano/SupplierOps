package com.supplierops.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * Base dei test API su consegne e incidenti: scenari pronti costruiti con le API reali.
 *
 * <p>Si consegna solo su un ordine approvato, quindi lo scenario parte dal percorso completo:
 * richiesta inviata, offerta presentata e selezionata, ordine creato, inviato e approvato da un
 * secondo procurement manager. Niente insert diretti: così il test verifica anche che i confini fra
 * i moduli (offerta → ordine → consegna) funzionino davvero.</p>
 */
public abstract class AbstractDeliveryApiTest extends AbstractOrderApiTest {

    /** Riga di consegna: riga dell'ordine e quantità arrivata con questa consegna. */
    protected static Map<String, Object> deliveredLine(String purchaseOrderLineId, String quantity) {
        Map<String, Object> line = new HashMap<>();
        line.put("purchaseOrderLineId", purchaseOrderLineId);
        line.put("quantity", new BigDecimal(quantity));
        return line;
    }

    /** Registrazione di una consegna: le righe sono obbligatorie, la nota è facoltativa. */
    protected ApiResponse createDelivery(String token, String orderId,
                                         List<Map<String, Object>> lines, String note) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("lines", lines);
        if (note != null) {
            payload.put("note", note);
        }
        return post("/api/v1/orders/" + orderId + "/deliveries", body(payload), token);
    }

    protected ApiResponse createDelivery(String token, String orderId,
                                         List<Map<String, Object>> lines) {
        return createDelivery(token, orderId, lines, null);
    }

    /** Identificativo di una consegna appena registrata: lo status viene verificato prima del corpo. */
    protected String deliveredId(ApiResponse response) {
        assertThat(response.status())
                .as("registrazione consegna non riuscita: %s", response.body())
                .isEqualTo(201);
        return response.json().get("id").asString();
    }

    /**
     * Ordine approvato da uno scenario già selezionato.
     *
     * @param buyerToken chi crea l'ordine
     * @param managerToken chi approva: deve essere un altro utente, il creatore non può approvare
     * @return identificativo dell'ordine pronto a ricevere merce
     */
    protected String approvedOrder(String buyerToken, String managerToken, OrderScenario scenario) {
        String orderId = createOrder(buyerToken, scenario);
        assertThat(action(buyerToken, orderId, "submit").status())
                .as("invio in approvazione non riuscito")
                .isEqualTo(200);
        assertThat(action(managerToken, orderId, "approve").status())
                .as("approvazione non riuscita")
                .isEqualTo(200);
        return orderId;
    }

    /** Creazione di un ordine con due righe, per verificare che l'adempimento guardi tutte le righe. */
    protected String approvedTwoLineOrder(String buyerToken, String managerToken) {
        String productOne = createProduct(buyerToken, "SKU-001", "Viti M6");
        String productTwo = createProduct(buyerToken, "SKU-002", "Dadi M6");
        String supplierId = createSupplier(buyerToken, "Alfa Srl", "IT11111111111");
        JsonNode rfq = createSentRfq(buyerToken, List.of(supplierId),
                List.of(requestedLine(productOne, "10"), requestedLine(productTwo, "4")));
        String offerId = submittedOffer(buyerToken, rfq, supplierId, "12.3456", 3);
        ApiResponse selection = post("/api/v1/rfqs/" + rfq.get("id").asString() + "/selection",
                body(Map.of("offerId", offerId)), buyerToken);
        assertThat(selection.status()).as("selezione fallita: %s", selection.body()).isEqualTo(200);
        return approvedOrder(buyerToken, managerToken, new OrderScenario(
                rfq.get("id").asString(), rfq.get("number").asString(), offerId, productOne,
                supplierId));
    }

    /** Identificativo della riga d'ordine del prodotto con questo SKU. */
    protected String orderLineId(String token, String orderId, String sku) {
        JsonNode lines = orderDetail(token, orderId).get("lines");
        for (int index = 0; index < lines.size(); index++) {
            if (sku.equals(lines.get(index).get("sku").asString())) {
                return lines.get(index).get("id").asString();
            }
        }
        throw new IllegalStateException("Riga d'ordine non trovata per lo SKU " + sku);
    }

    /** Quantità ricevuta cumulata di una riga, letta dal database. */
    protected BigDecimal quantityReceived(String orderId, String sku) {
        return jdbcTemplate.queryForObject("""
                select l.quantity_received from purchase_order_line l
                  join product p on p.id = l.product_id
                 where l.purchase_order_id = cast(? as uuid) and p.sku = ?
                """, BigDecimal.class, orderId, sku);
    }

    /** Stato di adempimento memorizzato sull'ordine. */
    protected String fulfillmentStatus(String orderId) {
        return jdbcTemplate.queryForObject(
                "select fulfillment_status from purchase_order where id = cast(? as uuid)",
                String.class, orderId);
    }

    protected int deliveryCount(String orderId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from delivery where purchase_order_id = cast(? as uuid)",
                Integer.class, orderId);
    }

    /** Somma delle quantità consegnate sull'ordine, verificata sul database. */
    protected BigDecimal deliveredTotal(String orderId) {
        return jdbcTemplate.queryForObject("""
                select coalesce(sum(dl.quantity_delivered), 0) from delivery_line dl
                  join delivery d on d.id = dl.delivery_id
                 where d.purchase_order_id = cast(? as uuid)
                """, BigDecimal.class, orderId);
    }

    /** Consegne di un ordine, con lo status verificato prima di leggere il corpo. */
    protected JsonNode deliveries(String token, String orderId) {
        ApiResponse response = get("/api/v1/orders/" + orderId + "/deliveries", token);
        assertThat(response.status())
                .as("elenco consegne non riuscito: %s", response.body())
                .isEqualTo(200);
        return response.json();
    }

    /** Dettaglio di una consegna, con lo status verificato prima di leggere il corpo. */
    protected JsonNode deliveryDetail(String token, String deliveryId) {
        ApiResponse response = get("/api/v1/deliveries/" + deliveryId, token);
        assertThat(response.status())
                .as("dettaglio consegna non riuscito: %s", response.body())
                .isEqualTo(200);
        return response.json();
    }
}
