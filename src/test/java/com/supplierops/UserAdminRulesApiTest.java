package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

/**
 * Regole che proteggono l'amministrazione del sistema.
 *
 * <p>Un amministratore non può disattivare il proprio account e nessuna operazione — disattivazione
 * o rimozione del ruolo {@code ADMIN} — può lasciare il sistema senza amministratori attivi. Le due
 * regole hanno codici distinti: {@code self_deactivation_forbidden} e {@code last_admin_protected}.
 * Il test di concorrenza fa partire due richieste vere con un {@code CountDownLatch} — senza attese
 * arbitrarie — e poi guarda il database: gli amministratori attivi non sono mai zero.</p>
 */
class UserAdminRulesApiTest extends AbstractApiIntegrationTest {

    @Test
    void adminCannotDeactivateThemselves() {
        AppUser admin = createUser("admin@example.com", UserRole.ADMIN);
        String token = loginAndGetAccessToken("admin@example.com");

        ApiResponse response = patch("/api/v1/users/" + admin.getId(),
                body(Map.of("active", false)), token);

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("self_deactivation_forbidden");
        // Nessuna modifica: l'utente resta attivo e può ancora autenticarsi.
        assertThat(isActive(admin.getId())).isTrue();
        assertThat(login("admin@example.com", DEFAULT_PASSWORD).status()).isEqualTo(200);
    }

    /**
     * Con due amministratori attivi la disattivazione dell'altro riesce; quando ne resta uno solo,
     * disattivarlo è rifiutato anche se a chiederlo è un amministratore con un token ancora valido.
     */
    @Test
    void deactivatingTheLastActiveAdminIsProtected() {
        AppUser first = createUser("first.admin@example.com", UserRole.ADMIN);
        AppUser second = createUser("second.admin@example.com", UserRole.ADMIN);
        String firstToken = loginAndGetAccessToken("first.admin@example.com");
        String secondToken = loginAndGetAccessToken("second.admin@example.com");

        ApiResponse deactivated = patch("/api/v1/users/" + second.getId(),
                body(Map.of("active", false)), firstToken);
        assertThat(deactivated.status()).isEqualTo(200);
        assertThat(deactivated.json().get("active").asBoolean()).isFalse();
        assertThat(activeAdmins()).isEqualTo(1);

        // Il token del secondo amministratore resta valido fino a scadenza (≤ 15 minuti): il
        // tentativo di disattivare l'ultimo amministratore attivo non deve riuscire.
        ApiResponse lastAdmin = patch("/api/v1/users/" + first.getId(),
                body(Map.of("active", false)), secondToken);

        assertThat(lastAdmin.status()).isEqualTo(409);
        assertThat(lastAdmin.code()).isEqualTo("last_admin_protected");
        assertThat(isActive(first.getId())).isTrue();
        assertThat(activeAdmins()).isEqualTo(1);
    }

    /** Togliere il ruolo ADMIN all'ultimo amministratore attivo è rifiutato quanto disattivarlo. */
    @Test
    void removingTheAdminRoleFromTheLastActiveAdminIsProtected() {
        AppUser first = createUser("first.admin@example.com", UserRole.ADMIN);
        AppUser second = createUser("second.admin@example.com", UserRole.ADMIN);
        String firstToken = loginAndGetAccessToken("first.admin@example.com");

        // Con un secondo amministratore attivo il ruolo ADMIN si può togliere all'altro.
        ApiResponse demoted = patch("/api/v1/users/" + second.getId(),
                body(Map.of("roles", List.of("BUYER"))), firstToken);
        assertThat(demoted.status()).isEqualTo(200);
        assertThat(demoted.json().get("roles").toString()).isEqualTo("[\"BUYER\"]");
        assertThat(activeAdmins()).isEqualTo(1);

        // Ora il primo è l'ultimo amministratore attivo: togliergli il ruolo lascerebbe zero admin.
        ApiResponse lastAdmin = patch("/api/v1/users/" + first.getId(),
                body(Map.of("roles", List.of("BUYER"))), firstToken);

        assertThat(lastAdmin.status()).isEqualTo(409);
        assertThat(lastAdmin.code()).isEqualTo("last_admin_protected");
        assertThat(rolesOf(first.getId())).contains("ADMIN");
        assertThat(activeAdmins()).isEqualTo(1);
    }

    /**
     * Due disattivazioni simultanee degli ultimi due amministratori: una sola riesce, l'altra
     * riceve {@code last_admin_protected} e nel database resta un amministratore attivo. Senza il
     * lock le due transazioni leggerebbero entrambe «due amministratori» e procederebbero insieme.
     */
    @Test
    void simultaneousDeactivationsNeverLeaveZeroActiveAdmins() throws Exception {
        AppUser first = createUser("first.admin@example.com", UserRole.ADMIN);
        AppUser second = createUser("second.admin@example.com", UserRole.ADMIN);
        String firstToken = loginAndGetAccessToken("first.admin@example.com");
        String secondToken = loginAndGetAccessToken("second.admin@example.com");

        List<ApiResponse> responses = simultaneously(
                () -> patch("/api/v1/users/" + second.getId(),
                        body(Map.of("active", false)), firstToken),
                () -> patch("/api/v1/users/" + first.getId(),
                        body(Map.of("active", false)), secondToken));

        assertThat(responses).extracting(ApiResponse::status).containsExactlyInAnyOrder(200, 409);
        ApiResponse rejected = responses.stream()
                .filter(response -> response.status() == 409)
                .findFirst()
                .orElseThrow();
        assertThat(rejected.code()).isEqualTo("last_admin_protected");
        assertThat(activeAdmins()).isEqualTo(1);
    }

    /** Esegue due richieste distinte facendole partire insieme. */
    private List<ApiResponse> simultaneously(Callable<ApiResponse> firstRequest,
                                             Callable<ApiResponse> secondRequest) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<ApiResponse>> futures = List.of(
                    executor.submit(() -> {
                        start.await();
                        return firstRequest.call();
                    }),
                    executor.submit(() -> {
                        start.await();
                        return secondRequest.call();
                    }));
            start.countDown();
            List<ApiResponse> responses = new ArrayList<>();
            for (Future<ApiResponse> future : futures) {
                responses.add(future.get(60, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean isActive(UUID userId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "select active from app_user where id = cast(? as uuid)",
                Boolean.class, userId.toString()));
    }

    private int activeAdmins() {
        return jdbcTemplate.queryForObject("""
                select count(*) from app_user u
                  join user_roles r on r.user_id = u.id
                 where u.active and r.role = 'ADMIN'
                """, Integer.class);
    }

    private List<String> rolesOf(UUID userId) {
        return jdbcTemplate.queryForList(
                "select role from user_roles where user_id = cast(? as uuid)",
                String.class, userId.toString());
    }
}
