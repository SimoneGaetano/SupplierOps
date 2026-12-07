package com.supplierops.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Generazione e hash del refresh token opaco, senza database.
 *
 * <p>Proprietà verificate: entropia/forma del token (Base64URL, 256 bit) e hash SHA-256
 * esadecimale deterministico. Sono le garanzie su cui si appoggia la persistenza: in database non
 * deve finire mai il token in chiaro.</p>
 */
class RefreshTokenGeneratorTest {

    private final RefreshTokenGenerator generator = new RefreshTokenGenerator();

    @Test
    void tokenIsBase64UrlAndLongEnough() {
        String token = generator.generate();

        assertThat(token).hasSize(43);
        assertThat(token).matches("[A-Za-z0-9_-]+");
        assertThat(token).doesNotContain("=", "+", "/");
    }

    @Test
    void tokensAreUnique() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            tokens.add(generator.generate());
        }
        assertThat(tokens).hasSize(1_000);
    }

    @Test
    void hashIsDeterministicSha256Hex() {
        String token = generator.generate();

        String first = generator.hash(token);
        String second = generator.hash(token);

        assertThat(first).isEqualTo(second);
        assertThat(first).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(first).isNotEqualTo(token);
    }

    @Test
    void differentTokensProduceDifferentHashes() {
        assertThat(generator.hash(generator.generate()))
                .isNotEqualTo(generator.hash(generator.generate()));
    }
}
