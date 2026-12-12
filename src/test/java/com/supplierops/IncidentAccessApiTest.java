package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractIncidentApiTest;
import com.supplierops.user.domain.UserRole;

/**
 * Accesso agli incidenti: ambito dei record e ruoli.
 *
 * <p>L'ambito è quello dell'ordine contestato: un buyer estraneo non vede la contestazione e non può
 * chiuderla, e riceve 404 come per un identificativo inesistente. Nell'elenco generale gli incidenti
 * altrui semplicemente non compaiono. Viewer e amministratore leggono ma non aprono né chiudono:
 * contestare un fornitore è un atto operativo di procurement.</p>
 */
class IncidentAccessApiTest extends AbstractIncidentApiTest {

    @Test
    void incidentsOfAnotherBuyersOrderLookInexistent() {
        String owner = buyerToken("buyer.one@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(owner, manager, selectedOffer(owner, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String incidentId = openedIncidentId(createIncident(owner, orderId, "SHORT_QUANTITY",
                "Mancano sei pezzi"));

        String stranger = loginAs("buyer.two@example.com", UserRole.BUYER);

        assertThat(createIncident(stranger, orderId, "OTHER", "Contestazione altrui").status())
                .isEqualTo(404);
        assertThat(get("/api/v1/orders/" + orderId + "/incidents", stranger).status())
                .isEqualTo(404);
        assertThat(get("/api/v1/incidents/" + incidentId, stranger).status()).isEqualTo(404);
        assertThat(closeIncident(stranger, incidentId, "resolve", "Chiusura altrui").status())
                .isEqualTo(404);
        assertThat(get("/api/v1/incidents?orderId=" + orderId, stranger).json()
                .get("totalElements").asInt()).isZero();

        // La contestazione è ancora aperta e appartiene al proprietario.
        assertThat(incidentDetail(owner, incidentId).get("status").asString()).isEqualTo("OPEN");
        assertThat(incidentsOfOrder(owner, orderId).size()).isEqualTo(1);
    }

    @Test
    void viewerAndAdminReadIncidentsButDoNotOpenOrCloseThem() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String incidentId = openedIncidentId(createIncident(buyer, orderId, "LATE_DELIVERY",
                "Consegna in ritardo"));

        for (String role : List.of("viewer", "admin")) {
            String token = loginAs(role + "@example.com",
                    role.equals("viewer") ? UserRole.VIEWER : UserRole.ADMIN);

            assertThat(get("/api/v1/incidents", token).status()).isEqualTo(200);
            assertThat(get("/api/v1/incidents/" + incidentId, token).status()).isEqualTo(200);
            assertThat(get("/api/v1/orders/" + orderId + "/incidents", token).status())
                    .isEqualTo(200);

            ApiResponse open = createIncident(token, orderId, "OTHER", "Non dovrebbe passare");
            assertThat(open.status()).isEqualTo(403);
            assertThat(open.code()).isEqualTo("access_denied");
            ApiResponse close = closeIncident(token, incidentId, "resolve", "Non dovrebbe passare");
            assertThat(close.status()).isEqualTo(403);
            assertThat(close.code()).isEqualTo("access_denied");
        }

        // Il procurement manager apre e chiude: è il suo mestiere.
        String managerIncident = openedIncidentId(createIncident(manager, orderId,
                "WRONG_ITEM", "Articolo non conforme"));
        assertThat(closeIncident(manager, managerIncident, "reject", "Articolo conforme").status())
                .isEqualTo(200);
        assertThat(incidentDetail(buyer, incidentId).get("status").asString()).isEqualTo("OPEN");
    }

    @Test
    void anonymousCannotTouchIncidents() {
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");
        String orderId = approvedOrder(buyer, manager, selectedOffer(buyer, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        String incidentId = openedIncidentId(createIncident(buyer, orderId, "OTHER", "Nota"));

        assertThat(get("/api/v1/incidents", null).status()).isEqualTo(401);
        assertThat(get("/api/v1/incidents/" + incidentId, null).status()).isEqualTo(401);
        assertThat(createIncident(null, orderId, "OTHER", "Anonimo").status()).isEqualTo(401);
        assertThat(closeIncident(null, incidentId, "resolve", "Anonimo").status()).isEqualTo(401);
        assertThat(get("/api/v1/orders/" + UUID.randomUUID() + "/incidents", null).status())
                .isEqualTo(401);
    }
}
