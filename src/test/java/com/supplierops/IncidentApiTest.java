package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractIncidentApiTest;

import tools.jackson.databind.JsonNode;

/**
 * Apertura delle contestazioni: campi obbligatori, riferimenti coerenti e nessun effetto sulle
 * quantità.
 *
 * <p>La regola più importante è quella che manca: registrare un incidente <strong>non</strong> cambia
 * la merce ricevuta né lo stato di adempimento. Le altre verificano che i riferimenti a consegna e
 * riga appartengano allo stesso ordine, cosa che le foreign key da sole non sanno dire.</p>
 */
class IncidentApiTest extends AbstractIncidentApiTest {

    /** Ordine approvato con una riga da 10 pezzi, di cui 4 già ricevuti. */
    private String orderWithPartialDelivery(String buyer, String manager) {
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(buyer, orderId, "SKU-001");
        deliveredId(createDelivery(buyer, orderId, List.of(deliveredLine(lineId, "4"))));
        return orderId;
    }

    @Test
    void anIncidentIsOpenedWithoutTouchingTheOrder() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = orderWithPartialDelivery(buyer, manager);

        ApiResponse response = createIncident(buyer, orderId, "DAMAGED_GOODS",
                "Due colli su quattro sono ammaccati");

        assertThat(response.status()).as(response.body()).isEqualTo(201);
        assertThat(response.header("Location")).contains("/api/v1/incidents/");
        JsonNode body = response.json();
        assertThat(body.get("status").asString()).isEqualTo("OPEN");
        assertThat(body.get("type").asString()).isEqualTo("DAMAGED_GOODS");
        assertThat(body.get("orderId").asString()).isEqualTo(orderId);
        assertThat(body.get("orderNumber").asString()).isNotBlank();
        assertThat(body.get("openedAt").asString()).isNotBlank();
        assertThat(body.get("openedBy").asString()).isNotBlank();
        assertThat(body.get("deliveryId").isNull()).isTrue();
        assertThat(body.get("resolvedAt").isNull()).isTrue();
        assertThat(body.get("resolutionNote").isNull()).isTrue();

        // Documentare un problema non corregge il dato: la merce è arrivata e resta registrata.
        assertThat(quantityReceived(orderId, "SKU-001")).isEqualByComparingTo("4");
        assertThat(fulfillmentStatus(orderId)).isEqualTo("PARTIALLY_RECEIVED");
        assertThat(jdbcTemplate.queryForObject("select count(*) from incident", Integer.class))
                .isEqualTo(1);

        JsonNode list = incidentsOfOrder(buyer, orderId);
        assertThat(list.size()).isEqualTo(1);
        assertThat(list.get(0).get("id").asString()).isEqualTo(body.get("id").asString());
        assertThat(incidentDetail(buyer, body.get("id").asString()).get("description").asString())
                .isEqualTo("Due colli su quattro sono ammaccati");
    }

    @Test
    void incidentReferencesMustBelongToTheSameOrder() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String lineId = orderLineId(buyer, orderId, "SKU-001");
        String deliveryId = deliveredId(createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "4"))));
        String deliveryLineId = deliveryDetail(buyer, deliveryId).get("lines").get(0)
                .get("id").asString();

        Map<String, Object> payload = new HashMap<>();
        payload.put("type", "SHORT_QUANTITY");
        payload.put("description", "Arrivati quattro pezzi su dieci");
        payload.put("deliveryId", deliveryId);
        payload.put("deliveryLineId", deliveryLineId);
        ApiResponse valid = createIncident(buyer, orderId, payload);
        assertThat(valid.status()).as(valid.body()).isEqualTo(201);
        assertThat(valid.json().get("deliveryId").asString()).isEqualTo(deliveryId);
        assertThat(valid.json().get("deliveryLineId").asString()).isEqualTo(deliveryLineId);

        // Una seconda consegna dello stesso ordine: la sua riga non appartiene alla prima.
        String secondDeliveryId = deliveredId(createDelivery(buyer, orderId,
                List.of(deliveredLine(lineId, "2"))));
        String secondDeliveryLineId = deliveryDetail(buyer, secondDeliveryId).get("lines").get(0)
                .get("id").asString();
        payload.put("deliveryLineId", secondDeliveryLineId);
        ApiResponse mixed = createIncident(buyer, orderId, payload);
        assertThat(mixed.status()).isEqualTo(400);
        assertThat(mixed.code()).isEqualTo("validation_failed");
        assertThat(mixed.json().get("errors").get(0).get("field").asString())
                .isEqualTo("deliveryLineId");

        // Consegna e riga di un altro ordine: 404, come se non esistessero.
        String otherOrderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-002",
                "Dadi M6", "Beta Srl", "IT22222222222", "5", "2.0000"));
        String otherLineId = orderLineId(buyer, otherOrderId, "SKU-002");
        String otherDeliveryId = deliveredId(createDelivery(buyer, otherOrderId,
                List.of(deliveredLine(otherLineId, "5"))));
        String otherDeliveryLineId = deliveryDetail(buyer, otherDeliveryId).get("lines").get(0)
                .get("id").asString();

        Map<String, Object> foreignDelivery = new HashMap<>();
        foreignDelivery.put("type", "OTHER");
        foreignDelivery.put("description", "Contestazione su una consegna altrui");
        foreignDelivery.put("deliveryId", otherDeliveryId);
        assertThat(createIncident(buyer, orderId, foreignDelivery).status()).isEqualTo(404);

        foreignDelivery.remove("deliveryId");
        foreignDelivery.put("deliveryLineId", otherDeliveryLineId);
        assertThat(createIncident(buyer, orderId, foreignDelivery).status()).isEqualTo(404);

        // Resta solo l'incidente valido.
        assertThat(jdbcTemplate.queryForObject("select count(*) from incident", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void typeAndDescriptionAreRequired() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));

        Map<String, Object> withoutType = new HashMap<>();
        withoutType.put("description", "Manca il tipo");
        ApiResponse missingType = createIncident(buyer, orderId, withoutType);
        assertThat(missingType.status()).isEqualTo(400);
        assertThat(missingType.code()).isEqualTo("validation_failed");
        assertThat(missingType.json().get("errors").get(0).get("field").asString())
                .isEqualTo("type");

        // Un tipo fuori dall'insieme chiuso è un errore di campo, non di deserializzazione.
        Map<String, Object> unknownType = new HashMap<>();
        unknownType.put("type", "LOST_PARCEL");
        unknownType.put("description", "Tipo inventato");
        ApiResponse invalidType = createIncident(buyer, orderId, unknownType);
        assertThat(invalidType.status()).isEqualTo(400);
        assertThat(invalidType.code()).isEqualTo("validation_failed");
        assertThat(invalidType.json().get("errors").get(0).get("field").asString())
                .isEqualTo("type");

        Map<String, Object> blankDescription = new HashMap<>();
        blankDescription.put("type", "OTHER");
        blankDescription.put("description", "   ");
        ApiResponse missingDescription = createIncident(buyer, orderId, blankDescription);
        assertThat(missingDescription.status()).isEqualTo(400);
        assertThat(missingDescription.code()).isEqualTo("validation_failed");

        assertThat(jdbcTemplate.queryForObject("select count(*) from incident", Integer.class))
                .isZero();
    }

    @Test
    void anIncidentIsClosedWithANoteAndOnlyFromOpen() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String incidentId = openedIncidentId(createIncident(buyer, orderId, "LATE_DELIVERY",
                "Consegna in ritardo di dieci giorni"));

        // La nota è obbligatoria: assente, vuota o di soli spazi non va bene.
        ApiResponse missing = closeIncident(buyer, incidentId, "resolve", null);
        assertThat(missing.status()).isEqualTo(400);
        assertThat(missing.code()).isEqualTo("resolution_note_required");
        ApiResponse blank = closeIncident(buyer, incidentId, "resolve", "   ");
        assertThat(blank.status()).isEqualTo(400);
        assertThat(blank.code()).isEqualTo("resolution_note_required");
        ApiResponse tooLong = closeIncident(buyer, incidentId, "resolve", "x".repeat(1001));
        assertThat(tooLong.status()).isEqualTo(400);
        assertThat(tooLong.code()).isEqualTo("validation_failed");
        assertThat(incidentDetail(buyer, incidentId).get("status").asString()).isEqualTo("OPEN");

        ApiResponse resolved = closeIncident(buyer, incidentId, "resolve",
                "Il fornitore ha consegnato il giorno successivo");
        assertThat(resolved.status()).as(resolved.body()).isEqualTo(200);
        assertThat(resolved.json().get("status").asString()).isEqualTo("RESOLVED");
        assertThat(resolved.json().get("resolutionNote").asString())
                .isEqualTo("Il fornitore ha consegnato il giorno successivo");
        assertThat(resolved.json().get("resolvedAt").asString()).isNotBlank();
        assertThat(resolved.json().get("resolvedBy").asString()).isNotBlank();

        // Da chiuso non si torna indietro: né risolvendo di nuovo né respingendo.
        ApiResponse again = closeIncident(buyer, incidentId, "resolve", "Secondo tentativo");
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("invalid_state_transition");
        ApiResponse rejectAfter = closeIncident(manager, incidentId, "reject", "Non accolto");
        assertThat(rejectAfter.status()).isEqualTo(409);
        assertThat(rejectAfter.code()).isEqualTo("invalid_state_transition");

        // Lo stato e i campi di esito sono coerenti anche nel database.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from incident
                 where status = 'RESOLVED' and resolved_by is not null
                   and resolved_at is not null and resolution_note is not null
                """, Integer.class)).isEqualTo(1);

        // Un secondo incidente si respinge con la sua nota.
        String rejectedId = openedIncidentId(createIncident(buyer, orderId, "WRONG_ITEM",
                "Arrivato l'articolo sbagliato"));
        ApiResponse rejected = closeIncident(manager, rejectedId, "reject",
                "Articolo conforme all'ordine");
        assertThat(rejected.status()).as(rejected.body()).isEqualTo(200);
        assertThat(rejected.json().get("status").asString()).isEqualTo("REJECTED");
        assertThat(rejected.json().get("resolutionNote").asString())
                .isEqualTo("Articolo conforme all'ordine");
    }

    @Test
    void incidentsAreListedFilteredAndSorted() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String firstOrder = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String damaged = openedIncidentId(createIncident(buyer, firstOrder, "DAMAGED_GOODS",
                "Colli ammaccati"));
        String late = openedIncidentId(createIncident(buyer, firstOrder, "LATE_DELIVERY",
                "Consegna in ritardo"));
        String secondOrder = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-002",
                "Dadi M6", "Beta Srl", "IT22222222222", "5", "2.0000"));
        String other = openedIncidentId(createIncident(buyer, secondOrder, "OTHER",
                "Nota interna"));
        assertThat(closeIncident(buyer, damaged, "resolve", "Sostituiti i colli").status())
                .isEqualTo(200);

        JsonNode all = get("/api/v1/incidents", buyer).json();
        assertThat(all.get("totalElements").asInt()).isEqualTo(3);
        // L'ordinamento predefinito è per apertura decrescente: si confronta con quello esplicito.
        assertThat(ids(all))
                .isEqualTo(ids(get("/api/v1/incidents?sort=openedAt,desc", buyer).json()));

        JsonNode byOrder = get("/api/v1/incidents?orderId=" + firstOrder, buyer).json();
        assertThat(byOrder.get("totalElements").asInt()).isEqualTo(2);
        assertThat(ids(byOrder)).containsExactlyInAnyOrder(damaged, late);

        JsonNode open = get("/api/v1/incidents?status=OPEN", buyer).json();
        assertThat(ids(open)).containsExactlyInAnyOrder(late, other);

        JsonNode byType = get("/api/v1/incidents?type=DAMAGED_GOODS", buyer).json();
        assertThat(ids(byType)).containsExactly(damaged);

        JsonNode combined = get("/api/v1/incidents?status=OPEN&type=LATE_DELIVERY", buyer).json();
        assertThat(ids(combined)).containsExactly(late);

        JsonNode page = get("/api/v1/incidents?size=2", buyer).json();
        assertThat(page.get("content").size()).isEqualTo(2);
        assertThat(page.get("totalPages").asInt()).isEqualTo(2);

        // Parametri fuori contratto: ordinamento, dimensione e stato non ammessi.
        assertThat(get("/api/v1/incidents?sort=createdBy,asc", buyer).status()).isEqualTo(400);
        assertThat(get("/api/v1/incidents?size=101", buyer).status()).isEqualTo(400);
        assertThat(get("/api/v1/incidents?status=DONE", buyer).status()).isEqualTo(400);
        assertThat(get("/api/v1/incidents/" + UUID.randomUUID(), buyer).status()).isEqualTo(404);
    }

    /** Identificativi degli elementi di una pagina, nell'ordine restituito. */
    private List<String> ids(JsonNode page) {
        List<String> ids = new ArrayList<>();
        JsonNode content = page.get("content");
        for (int index = 0; index < content.size(); index++) {
            ids.add(content.get(index).get("id").asString());
        }
        return ids;
    }
}
