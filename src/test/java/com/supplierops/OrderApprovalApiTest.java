package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractOrderApiTest;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

/**
 * Approvazione e rifiuto degli ordini: separazione dei compiti, motivazione e concorrenza.
 *
 * <p>Il cuore è il divieto di auto-approvazione: serve un secondo procurement manager, anche quando
 * il creatore ha già il ruolo giusto. La concorrenza è provata con due richieste davvero simultanee,
 * senza attese arbitrarie, e l'esito si verifica sul database.</p>
 */
class OrderApprovalApiTest extends AbstractOrderApiTest {

    private ApiResponse reject(String token, String orderId, String reason) {
        return post("/api/v1/orders/" + orderId + "/reject", body(Map.of("reason", reason)), token);
    }

    @Test
    void anotherProcurementManagerApprovesTheOrder() {
        String buyer = buyerToken("buyer@example.com");
        AppUser manager = createUser("pm@example.com", UserRole.PROCUREMENT_MANAGER);
        String pm = loginAndGetAccessToken("pm@example.com");
        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));
        assertThat(action(buyer, orderId, "submit").status()).isEqualTo(200);

        ApiResponse approved = action(pm, orderId, "approve");

        assertThat(approved.status()).isEqualTo(200);
        assertThat(approved.json().get("status").asString()).isEqualTo("APPROVED");
        assertThat(approved.json().get("approvedBy").asString())
                .isEqualTo(manager.getId().toString());
        assertThat(approved.json().get("approvedAt").asString()).isNotBlank();
        assertThat(jdbcTemplate.queryForObject(
                "select approved_by from purchase_order where id = cast(? as uuid)", String.class,
                orderId)).isEqualTo(manager.getId().toString());

        // Una seconda approvazione non è ammessa: lo stato è già cambiato.
        ApiResponse again = action(pm, orderId, "approve");
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("invalid_state_transition");
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from purchase_order where status = 'APPROVED' "
                        + "and approved_by is not null", Integer.class)).isEqualTo(1);
    }

    @Test
    void aManagerCannotApproveItsOwnOrder() {
        // Chi crea l'ordine è già un procurement manager: il ruolo non basta.
        String manager = pmToken("pm@example.com");
        String orderId = createOrder(manager, selectedOffer(manager, "SKU-001", "Viti M6",
                "Alfa Srl", "IT11111111111", "10", "12.3456"));
        assertThat(action(manager, orderId, "submit").status()).isEqualTo(200);

        ApiResponse self = action(manager, orderId, "approve");

        assertThat(self.status()).isEqualTo(409);
        assertThat(self.code()).isEqualTo("self_approval_forbidden");
        assertThat(orderDetail(manager, orderId).get("status").asString())
                .isEqualTo("PENDING_APPROVAL");
        assertThat(jdbcTemplate.queryForObject(
                "select approved_by from purchase_order where id = cast(? as uuid)", String.class,
                orderId)).isNull();

        // Un altro manager, sullo stesso ordine, approva senza problemi.
        String otherManager = pmToken("pm.two@example.com");
        assertThat(action(otherManager, orderId, "approve").status()).isEqualTo(200);
    }

    @Test
    void rejectionRequiresAReasonAndOnlyFromPendingApproval() {
        String buyer = buyerToken("buyer@example.com");
        String pm = pmToken("pm@example.com");
        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));

        // Da bozza non si rifiuta: prima l'ordine si sottopone.
        ApiResponse fromDraft = reject(pm, orderId, "Prezzo fuori mercato");
        assertThat(fromDraft.status()).isEqualTo(409);
        assertThat(fromDraft.code()).isEqualTo("invalid_state_transition");

        assertThat(action(buyer, orderId, "submit").status()).isEqualTo(200);

        ApiResponse missing = post("/api/v1/orders/" + orderId + "/reject", "{}", pm);
        assertThat(missing.status()).isEqualTo(400);
        assertThat(missing.code()).isEqualTo("rejection_reason_required");
        ApiResponse blank = reject(pm, orderId, "   ");
        assertThat(blank.status()).isEqualTo(400);
        assertThat(blank.code()).isEqualTo("rejection_reason_required");
        // Una motivazione troppo lunga è un errore di formato del campo, non di dominio.
        ApiResponse tooLong = reject(pm, orderId, "x".repeat(501));
        assertThat(tooLong.status()).isEqualTo(400);
        assertThat(tooLong.code()).isEqualTo("validation_failed");
        // Nessuna delle due richieste ha cambiato lo stato.
        assertThat(orderDetail(buyer, orderId).get("status").asString())
                .isEqualTo("PENDING_APPROVAL");

        ApiResponse rejected = reject(pm, orderId, "Prezzo fuori mercato");
        assertThat(rejected.status()).isEqualTo(200);
        assertThat(rejected.json().get("status").asString()).isEqualTo("REJECTED");
        assertThat(rejected.json().get("rejectionReason").asString())
                .isEqualTo("Prezzo fuori mercato");
        assertThat(rejected.json().get("approvedBy").isNull()).isTrue();

        // Rifiutato è terminale anche per l'approvazione.
        ApiResponse approveAfter = action(pm, orderId, "approve");
        assertThat(approveAfter.status()).isEqualTo(409);
        assertThat(approveAfter.code()).isEqualTo("invalid_state_transition");
    }

    @Test
    void onlyProcurementManagersCanApproveOrReject() {
        String buyer = buyerToken("buyer@example.com");
        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));
        assertThat(action(buyer, orderId, "submit").status()).isEqualTo(200);

        String viewer = loginAs("viewer@example.com", UserRole.VIEWER);
        String admin = loginAs("admin@example.com", UserRole.ADMIN);

        // Il buyer che ha creato l'ordine, il viewer e l'admin non approvano e non rifiutano: il
        // ruolo è una regola dell'endpoint, non una scelta del client.
        for (String token : List.of(buyer, viewer, admin)) {
            ApiResponse approve = action(token, orderId, "approve");
            assertThat(approve.status()).isEqualTo(403);
            assertThat(approve.code()).isEqualTo("access_denied");
            ApiResponse reject = reject(token, orderId, "Non approvo");
            assertThat(reject.status()).isEqualTo(403);
            assertThat(reject.code()).isEqualTo("access_denied");
        }
        assertThat(orderDetail(buyer, orderId).get("status").asString())
                .isEqualTo("PENDING_APPROVAL");
    }

    @Test
    void concurrentApprovalsProduceASingleApproval() throws Exception {
        String buyer = buyerToken("buyer@example.com");
        String pm = pmToken("pm@example.com");
        String orderId = createOrder(buyer, selectedOffer(buyer, "SKU-001", "Viti M6", "Alfa Srl",
                "IT11111111111", "10", "12.3456"));
        assertThat(action(buyer, orderId, "submit").status()).isEqualTo(200);

        // Due approvazioni vere, sullo stesso istante: il latch le fa partire insieme, senza attese.
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ApiResponse>> futures = new ArrayList<>();
        try {
            for (int attempt = 0; attempt < 2; attempt++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return action(pm, orderId, "approve");
                }));
            }
            start.countDown();
            List<ApiResponse> responses = new ArrayList<>();
            for (Future<ApiResponse> future : futures) {
                responses.add(future.get(60, TimeUnit.SECONDS));
            }

            // Un solo esito positivo; l'altro è un conflitto, non una seconda approvazione.
            assertThat(responses).extracting(ApiResponse::status)
                    .containsExactlyInAnyOrder(200, 409);
            ApiResponse conflict = responses.stream()
                    .filter(response -> response.status() == 409)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.code()).isIn("version_conflict", "invalid_state_transition");
        } finally {
            executor.shutdownNow();
        }

        // L'asserzione che conta è sul database: una sola transizione registrata e un solo
        // approvatore. Il contatore di versione è salito due volte — invio (0 → 1) e approvazione
        // (1 → 2) — e non tre: il tentativo fallito non ha scritto nulla.
        assertThat(ordersInStatus("APPROVED")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from purchase_order where approved_by is not null",
                Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "select version from purchase_order where id = cast(? as uuid)", Long.class,
                orderId)).isEqualTo(2L);
    }
}
