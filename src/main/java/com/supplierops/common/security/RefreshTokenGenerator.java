package com.supplierops.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

/**
 * Generazione e hash dei refresh token opachi.
 *
 * <p>Il token è composto da 32 byte casuali ({@code SecureRandom}, 256 bit) codificati Base64URL
 * senza padding: 43 caratteri utilizzabili in JSON e header senza escaping. Nel database va solo
 * l'hash SHA-256 in esadecimale: un dump del database non consegna sessioni valide.</p>
 *
 * <p>SHA-256 è adeguato perché il token ha entropia piena e non è indovinabile; una password,
 * che è a bassa entropia, richiede invece un algoritmo lento come BCrypt.</p>
 */
@Component
public class RefreshTokenGenerator {

    private static final int TOKEN_BYTES = 32;
    private static final String HASH_ALGORITHM = "SHA-256";

    private final SecureRandom secureRandom = new SecureRandom();
    private final Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
    private final HexFormat hexFormat = HexFormat.of();

    /** Nuovo token opaco, mai ripetibile in pratica (2^256 possibilità). */
    public String generate() {
        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        return encoder.encodeToString(randomBytes);
    }

    /** Hash SHA-256 esadecimale (64 caratteri) del token: è questo valore che finisce in database. */
    public String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            return hexFormat.formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 non disponibile nella JVM", exception);
        }
    }
}
