package com.supplierops.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * Base dei test sui report: scenari costruiti con le API reali e una sola scorciatoia dichiarata.
 *
 * <p>Ogni ordine nasce dal percorso completo (fornitore, prodotto, richiesta, offerta, selezione,
 * creazione, invio, approvazione) e ogni consegna passa dall'API. L'unica scrittura diretta è la
 * <strong>data di approvazione</strong>, spostata indietro di qualche giorno: serve a distinguere un
 * fornitore puntuale da uno in ritardo, perché l'applicazione non permette di approvare nel passato
 * e aspettare giorni in un test non è un'opzione. Come per le scadenze, la data arriva da
 * {@link #TODAY} e non da {@code now()} del database, il cui fuso dipende dal container.</p>
 */
public abstract class AbstractReportApiTest extends AbstractIncidentApiTest {

    /**
     * Ordine approvato per un fornitore e un prodotto già esistenti.
     *
     * @param buyerToken chi crea l'ordine
     * @param managerToken chi approva: deve essere un altro utente, il creatore non può approvare
     * @param supplierId fornitore invitato alla richiesta
     * @param productId prodotto ordinato
     * @param quantity quantità richiesta
     * @param unitPrice prezzo unitario dell'offerta
     * @param leadTimeDays giorni di consegna promessi nell'offerta, copiati nello snapshot
     * @return identificativo dell'ordine approvato
     */
    protected String approvedOrderFor(String buyerToken, String managerToken, String supplierId,
                                      String productId, String quantity, String unitPrice,
                                      int leadTimeDays) {
        JsonNode rfq = createSentRfq(buyerToken, List.of(supplierId),
                List.of(requestedLine(productId, quantity)));
        String offerId = submittedOffer(buyerToken, rfq, supplierId, unitPrice, leadTimeDays);
        ApiResponse selection = post("/api/v1/rfqs/" + rfq.get("id").asString() + "/selection",
                body(Map.of("offerId", offerId)), buyerToken);
        assertThat(selection.status()).as("selezione fallita: %s", selection.body()).isEqualTo(200);
        String orderId = createdOrderId(createOrder(buyerToken, offerId));
        assertThat(action(buyerToken, orderId, "submit").status())
                .as("invio in approvazione non riuscito").isEqualTo(200);
        assertThat(action(managerToken, orderId, "approve").status())
                .as("approvazione non riuscita").isEqualTo(200);
        return orderId;
    }

    /**
     * Sposta indietro la data di approvazione: è l'equivalente di aspettare, senza attese.
     *
     * <p>La mezzanotte UTC rende deterministico il calcolo dei giorni: la prima consegna, registrata
     * adesso, dista esattamente {@code daysAgo} giorni di calendario dall'approvazione.</p>
     */
    protected void backdateApproval(String orderId, int daysAgo) {
        Instant approvedAt = TODAY.minusDays(daysAgo).atStartOfDay(ZoneOffset.UTC).toInstant();
        int updated = jdbcTemplate.update(
                "update purchase_order set approved_at = ? where id = cast(? as uuid)",
                Timestamp.from(approvedAt), orderId);
        assertThat(updated).as("data di approvazione non aggiornata per l'ordine %s", orderId)
                .isEqualTo(1);
    }

    /** Registra una consegna della quantità indicata per la riga con questo SKU. */
    protected void deliver(String token, String orderId, String sku, String quantity) {
        ApiResponse response = createDelivery(token, orderId,
                List.of(deliveredLine(orderLineId(token, orderId, sku), quantity)));
        assertThat(response.status())
                .as("registrazione consegna non riuscita: %s", response.body()).isEqualTo(201);
    }

    /** Elenco dei report, con la query string già composta; lo status deve essere 200. */
    protected JsonNode reportPage(String token, String query) {
        ApiResponse response = get("/api/v1/reports/suppliers" + query, token);
        assertThat(response.status())
                .as("elenco report non riuscito: %s", response.body()).isEqualTo(200);
        return response.json();
    }

    /** Dettaglio dei report di un fornitore; lo status deve essere 200. */
    protected JsonNode supplierReport(String token, String supplierId, String query) {
        ApiResponse response = get("/api/v1/reports/suppliers/" + supplierId + query, token);
        assertThat(response.status())
                .as("dettaglio report non riuscito: %s", response.body()).isEqualTo(200);
        return response.json();
    }

    /** Voce dell'elenco di un fornitore, cercata per nome. */
    protected static JsonNode entryOf(JsonNode page, String supplierName) {
        JsonNode content = page.get("content");
        for (int index = 0; index < content.size(); index++) {
            if (supplierName.equals(content.get(index).get("supplierName").asString())) {
                return content.get(index);
            }
        }
        throw new IllegalStateException("Fornitore " + supplierName + " assente dal report");
    }
}
