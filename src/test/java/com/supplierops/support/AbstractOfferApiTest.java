package com.supplierops.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * Base dei test API sulle offerte: scenari pronti (fornitore, prodotto, richiesta inviata,
 * offerta completa) costruiti con le API reali.
 *
 * <p>Le richieste di offerta nascono come in un flusso vero — bozza, righe, invitati, invio — perché
 * un'offerta esiste solo se qualcuno l'ha chiesta. Quando un test ha bisogno di un documento
 * "vecchio" (richiesta scaduta, offerta scaduta) la data viene retrodatata nel database: è
 * l'equivalente di aspettare giorni, senza attese e senza dipendere dall'orologio della macchina.
 * Il confronto con "oggi" resta quello dell'applicazione, che legge il proprio {@code Clock}.</p>
 */
public abstract class AbstractOfferApiTest extends AbstractApiIntegrationTest {

    protected String buyerToken(String email) {
        return loginAs(email, UserRole.BUYER);
    }

    protected String createSupplier(String token, String name, String vatNumber) {
        ApiResponse response = post("/api/v1/suppliers",
                body(Map.of("name", name, "vatNumber", vatNumber, "countryCode", "IT")), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione fornitore fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    protected String createProduct(String token, String sku, String name) {
        ApiResponse response = post("/api/v1/products",
                body(Map.of("sku", sku, "name", name, "unitOfMeasure", "PIECE")), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione prodotto fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    /** Riga di richiesta di offerta: prodotto e quantità richiesta. */
    protected static Map<String, Object> requestedLine(String productId, String quantity) {
        Map<String, Object> line = new HashMap<>();
        line.put("productId", productId);
        line.put("quantity", new BigDecimal(quantity));
        return line;
    }

    /** Riga d'offerta: riga della richiesta, prezzo unitario e giorni di consegna. */
    protected static Map<String, Object> quotedLine(String rfqLineId, String unitPrice, int leadTimeDays) {
        Map<String, Object> line = new HashMap<>();
        line.put("rfqLineId", rfqLineId);
        line.put("unitPrice", new BigDecimal(unitPrice));
        line.put("leadTimeDays", leadTimeDays);
        return line;
    }

    protected JsonNode createRfq(String token, List<Map<String, Object>> lines,
                                 List<String> supplierIds) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("title", "Fabbisogno di reparto");
        payload.put("dueDate", TODAY.plusDays(10).toString());
        payload.put("lines", lines);
        payload.put("suppliers", supplierIds);
        ApiResponse response = post("/api/v1/rfqs", body(payload), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione RFQ fallita: " + response.body());
        }
        return response.json();
    }

    /** Richiesta inviata ai fornitori indicati: da qui si possono registrare offerte. */
    protected JsonNode createSentRfq(String token, List<String> supplierIds,
                                     List<Map<String, Object>> lines) {
        JsonNode rfq = createRfq(token, lines, supplierIds);
        ApiResponse sent = post("/api/v1/rfqs/" + rfq.get("id").asString() + "/send", "", token);
        if (sent.status() != 200) {
            throw new IllegalStateException("Invio RFQ fallito: " + sent.body());
        }
        return sent.json();
    }

    protected List<String> rfqLineIds(JsonNode rfq, String token) {
        String rfqId = rfq.get("id").asString();
        List<String> ids = new ArrayList<>();
        JsonNode lines = get("/api/v1/rfqs/" + rfqId, token).json().get("lines");
        for (int index = 0; index < lines.size(); index++) {
            ids.add(lines.get(index).get("id").asString());
        }
        return ids;
    }

    /** Identificativo della riga di richiesta che quota il prodotto con questo SKU. */
    protected String rfqLineId(JsonNode rfq, String sku, String token) {
        String rfqId = rfq.get("id").asString();
        JsonNode lines = get("/api/v1/rfqs/" + rfqId, token).json().get("lines");
        for (int index = 0; index < lines.size(); index++) {
            if (sku.equals(lines.get(index).get("sku").asString())) {
                return lines.get(index).get("id").asString();
            }
        }
        throw new IllegalStateException("Riga non trovata per lo SKU " + sku);
    }

    protected ApiResponse createOffer(String token, String rfqId, String supplierId,
                                      LocalDate validUntil) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("supplierId", supplierId);
        if (validUntil != null) {
            payload.put("validUntil", validUntil.toString());
        }
        return post("/api/v1/rfqs/" + rfqId + "/offers", body(payload), token);
    }

    /** Identificativo di un'offerta appena creata: lo status viene verificato prima del corpo. */
    protected String createdOfferId(ApiResponse response) {
        assertThat(response.status())
                .as("creazione offerta non riuscita: %s", response.body())
                .isEqualTo(201);
        return response.json().get("id").asString();
    }

    /** Offerta completa e presentata: una riga per ogni riga della richiesta, poi invio. */
    protected String submittedOffer(String token, JsonNode rfq, String supplierId, String unitPrice,
                                    int leadTimeDays) {
        String rfqId = rfq.get("id").asString();
        ApiResponse created = createOffer(token, rfqId, supplierId, TODAY.plusDays(30));
        if (created.status() != 201) {
            throw new IllegalStateException("Creazione offerta fallita: " + created.body());
        }
        String offerId = created.json().get("id").asString();
        List<Map<String, Object>> lines = new ArrayList<>();
        for (String rfqLineId : rfqLineIds(rfq, token)) {
            lines.add(quotedLine(rfqLineId, unitPrice, leadTimeDays));
        }
        ApiResponse withLines = put("/api/v1/offers/" + offerId + "/lines",
                body(Map.of("lines", lines)), token);
        if (withLines.status() != 200) {
            throw new IllegalStateException("Righe offerta fallite: " + withLines.body());
        }
        ApiResponse submitted = post("/api/v1/offers/" + offerId + "/submit", "", token);
        if (submitted.status() != 200) {
            throw new IllegalStateException("Presentazione offerta fallita: " + submitted.body());
        }
        return offerId;
    }

    /**
     * Porta la scadenza della richiesta a ieri, secondo l'orologio dell'applicazione.
     *
     * <p>La data viene scritta nel database perché l'API non permette di inviare una richiesta già
     * scaduta. È l'equivalente di aspettare, senza attese. Il valore arriva da {@link #TODAY} come
     * parametro e <strong>non</strong> da {@code current_date}: la data del database dipende dal fuso
     * del container, che non è quello dell'applicazione — la stessa trappola che questa correzione
     * chiude.</p>
     */
    protected void expireRfq(String rfqId) {
        jdbcTemplate.update("""
                update rfq set due_date = ? where id = cast(? as uuid)
                """, TODAY.minusDays(1), rfqId);
    }

    /** Porta la validità dichiarata dall'offerta a ieri: non è più selezionabile né presentabile. */
    protected void expireOffer(String offerId) {
        jdbcTemplate.update("""
                update offer set valid_until = ? where id = cast(? as uuid)
                """, TODAY.minusDays(1), offerId);
    }

    protected int count(String table) {
        return jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class);
    }

    /** Valori di un campo testuale di un array JSON, nell'ordine restituito. */
    protected List<String> texts(JsonNode array, String field) {
        List<String> values = new ArrayList<>();
        for (int index = 0; index < array.size(); index++) {
            values.add(array.get(index).get(field).asString());
        }
        return values;
    }
}
