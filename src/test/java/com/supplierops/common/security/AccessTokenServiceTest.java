package com.supplierops.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;

/**
 * Access token: algoritmo, claim e durata, verificati decodificando il token prodotto.
 *
 * <p>Il test usa lo stesso encoder/decoder HS256 della configurazione applicativa, con un segreto
 * di test: verifica il contratto del token senza avviare il contesto Spring.</p>
 */
class AccessTokenServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdef0123456789abcdef";
    private static final Instant NOW = Instant.parse("2026-12-06T10:00:00Z");
    private static final UUID SESSION_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private final SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    private final Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final JwtEncoder encoder =
            NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    private final JwtDecoder decoder = decoderWithFixedClock();
    private final SecurityProperties properties = new SecurityProperties(
            new SecurityProperties.Jwt(SECRET, "supplierops", "supplierops-api"),
            Duration.ofMinutes(15), Duration.ofDays(7), Duration.ofSeconds(60));
    private final AccessTokenService service = new AccessTokenService(encoder, properties, fixedClock);

    /** Decoder che valida la scadenza rispetto all'orologio fissato dal test, non a quello reale. */
    private JwtDecoder decoderWithFixedClock() {
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator();
        timestampValidator.setClock(fixedClock);
        nimbus.setJwtValidator(timestampValidator);
        return nimbus;
    }

    @Test
    void createsHs256TokenWithExpectedClaims() {
        UUID userId = UUID.randomUUID();

        String token = service.createAccessToken(userId, List.of("ADMIN", "BUYER"), SESSION_ID);
        Jwt jwt = decoder.decode(token);

        assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
        assertThat(jwt.getTokenValue().split("\\.")).hasSize(3);
        assertThat(jwt.getSubject()).isEqualTo(userId.toString());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("supplierops");
        assertThat(jwt.getAudience()).containsExactly("supplierops-api");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ADMIN", "BUYER");
        assertThat(jwt.getClaimAsString("sid")).isEqualTo(SESSION_ID.toString());
        assertThat(jwt.getId()).isNotBlank();
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(jwt.getClaimAsString("email")).isNull();
    }

    @Test
    void eachTokenHasItsOwnJti() {
        UUID userId = UUID.randomUUID();

        Jwt first = decoder.decode(service.createAccessToken(userId, List.of("VIEWER"), SESSION_ID));
        Jwt second = decoder.decode(service.createAccessToken(userId, List.of("VIEWER"), SESSION_ID));

        assertThat(first.getId()).isNotEqualTo(second.getId());
    }

    @Test
    void exposesTtlInSeconds() {
        assertThat(service.accessTokenTtlSeconds()).isEqualTo(900);
    }
}

