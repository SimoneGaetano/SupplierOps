package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Access token scaduto: 401 come qualunque token non valido.
 *
 * <p>Il TTL è accorciato a 1 secondo e il clock skew a zero solo in questo contesto di test: non si
 * aspetta il quarto d'ora reale e non si accetta per errore un token scaduto grazie alla tolleranza
 * di orologio di default (60 secondi).</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "supplierops.security.access-token-ttl=1s",
                "supplierops.security.clock-skew=0s"
        })
class AccessTokenExpiryApiTest extends AbstractApiIntegrationTest {

    @Test
    void expiredAccessTokenIsRejected() throws InterruptedException {
        createUser("buyer@example.com", UserRole.BUYER);
        String accessToken = loginAndGetAccessToken("buyer@example.com");
        assertThat(get("/api/v1/auth/me", accessToken).status()).isEqualTo(200);

        Thread.sleep(1_500);

        ApiResponse response = get("/api/v1/auth/me", accessToken);
        assertThat(response.status()).isEqualTo(401);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("unauthorized");
    }
}
