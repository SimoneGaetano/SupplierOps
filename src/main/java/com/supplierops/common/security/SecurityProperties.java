package com.supplierops.common.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametri di sicurezza esterni alla configurazione fissa.
 *
 * <p>Durate e issuer/audience stanno in {@code application.yml} sotto {@code supplierops.security.*}
 * (e quindi possono essere sovrascritti nei test). Il segreto JWT <strong>non</strong> ha un valore
 * nel repository: arriva solo da {@code SUPPLIEROPS_JWT_SECRET}; un valore assente o più corto di
 * 256 bit fa fallire l'avvio con un messaggio esplicito.</p>
 *
 * @param jwt segreto, issuer e audience dei token
 * @param accessTokenTtl durata dell'access token (default 15 minuti)
 * @param refreshTokenTtl durata massima di una famiglia di refresh token (default 7 giorni)
 * @param clockSkew tolleranza di orologio accettata in validazione (default 60 secondi)
 */
@ConfigurationProperties(prefix = "supplierops.security")
public record SecurityProperties(Jwt jwt, Duration accessTokenTtl, Duration refreshTokenTtl,
                                 Duration clockSkew) {

    /**
     * @param secret segreto HMAC (>= 32 byte), da variabile d'ambiente
     * @param issuer valore del claim {@code iss}
     * @param audience valore atteso nel claim {@code aud}
     */
    public record Jwt(String secret, String issuer, String audience) {
    }
}
