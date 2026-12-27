package com.supplierops.common.security;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

/**
 * Emissione degli access token JWT HS256.
 *
 * <p>Il token contiene solo ciò che serve a prendere decisioni di autorizzazione senza un lookup
 * in database: {@code sub} (id utente), {@code roles}, {@code jti} (identificativo del token),
 * {@code sid} (identificativo della sessione: la famiglia del refresh token da cui il token è
 * stato emesso), più {@code iss}, {@code aud}, {@code iat} ed {@code exp}. L'email non viaggia
 * nel token: è un dato personale e non serve al controllo degli accessi.</p>
 *
 * <p>{@code sid} serve all'elenco delle sessioni attive: dice quale sessione è quella corrente
 * senza leggere il cookie del refresh, che accompagna solo le rotte di sessione web. La famiglia
 * resta la stessa a ogni rotazione, quindi {@code sid} non cambia con i rinnovi.</p>
 *
 * <p>Il token è firmato con il segreto HMAC configurato; il decoder ricostruisce le authorities
 * dal claim {@code roles} aggiungendo il prefisso {@code ROLE_}. La durata arriva da
 * {@link SecurityProperties}, quindi i test possono accorciarla senza toccare il codice.</p>
 */
@Service
public class AccessTokenService {

    private final JwtEncoder jwtEncoder;
    private final SecurityProperties properties;
    private final Clock clock;

    public AccessTokenService(JwtEncoder jwtEncoder, SecurityProperties properties, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    public String createAccessToken(UUID userId, Collection<String> roles, UUID sessionId) {
        Instant issuedAt = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.jwt().issuer())
                .audience(List.of(properties.jwt().audience()))
                .subject(userId.toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(properties.accessTokenTtl()))
                .id(UUID.randomUUID().toString())
                .claim("roles", List.copyOf(roles))
                .claim("sid", sessionId.toString())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long accessTokenTtlSeconds() {
        return properties.accessTokenTtl().toSeconds();
    }
}
