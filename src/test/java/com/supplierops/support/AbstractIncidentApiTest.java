package com.supplierops.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * Base dei test API sugli incidenti: apertura, chiusura e lettura.
 *
 * <p>Un incidente vive su un ordine, quindi si parte da un ordine approvato e, quando serve, da una
 * consegna registrata: la contestazione non richiede merce arrivata, ma i casi realistici la citano.
 * I riferimenti (identificativo della consegna e della riga di consegna) si leggono dalle risposte
 * reali, non si inventano.</p>
 */
public abstract class AbstractIncidentApiTest extends AbstractDeliveryApiTest {

    /** Apertura di un incidente con i due campi obbligatori. */
    protected ApiResponse createIncident(String token, String orderId, String type,
                                         String description) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", type);
        payload.put("description", description);
        return post("/api/v1/orders/" + orderId + "/incidents", body(payload), token);
    }

    /** Apertura di un incidente con un payload costruito dal test, anche incompleto. */
    protected ApiResponse createIncident(String token, String orderId, Map<String, Object> payload) {
        return post("/api/v1/orders/" + orderId + "/incidents", body(payload), token);
    }

    /** Identificativo di un incidente appena aperto: lo status viene verificato prima del corpo. */
    protected String openedIncidentId(ApiResponse response) {
        assertThat(response.status())
                .as("apertura incidente non riuscita: %s", response.body())
                .isEqualTo(201);
        return response.json().get("id").asString();
    }

    /** Chiusura di un incidente: {@code resolve} o {@code reject}, con nota facoltativa nel payload. */
    protected ApiResponse closeIncident(String token, String incidentId, String action,
                                        String note) {
        Map<String, Object> payload = new HashMap<>();
        if (note != null) {
            payload.put("note", note);
        }
        return post("/api/v1/incidents/" + incidentId + "/" + action, body(payload), token);
    }

    /** Incidenti di un ordine, con lo status verificato prima di leggere il corpo. */
    protected JsonNode incidentsOfOrder(String token, String orderId) {
        ApiResponse response = get("/api/v1/orders/" + orderId + "/incidents", token);
        assertThat(response.status())
                .as("elenco incidenti non riuscito: %s", response.body())
                .isEqualTo(200);
        return response.json();
    }

    /** Dettaglio di un incidente, con lo status verificato prima di leggere il corpo. */
    protected JsonNode incidentDetail(String token, String incidentId) {
        ApiResponse response = get("/api/v1/incidents/" + incidentId, token);
        assertThat(response.status())
                .as("dettaglio incidente non riuscito: %s", response.body())
                .isEqualTo(200);
        return response.json();
    }
}
