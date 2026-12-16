package com.supplierops.intake.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Confronto della chiave dell'endpoint di intake.
 *
 * <p>Il comportamento da verificare è banale solo in apparenza: una chiave non configurata non
 * deve accettare nulla (l'endpoint risponde {@code 503} invece di diventare pubblico per una
 * variabile d'ambiente dimenticata), una chiave configurata deve accettare esattamente il proprio
 * valore e nient'altro. Il confronto usa {@code MessageDigest.isEqual}: un test non può misurare
 * il tempo, ma può fissare che la lunghezza diversa e il prefisso giusto non passino.</p>
 */
class IntakeApiKeyTest {

    private static final String KEY = "chiave-di-intake-di-prova-0123456789";

    @Test
    void aMissingKeyMeansTheEndpointIsNotConfigured() {
        IntakeApiKey missing = new IntakeApiKey(null);
        IntakeApiKey blank = new IntakeApiKey("   ");

        assertThat(missing.isConfigured()).isFalse();
        assertThat(blank.isConfigured()).isFalse();
        assertThat(missing.matches(KEY)).isFalse();
        assertThat(missing.matches(null)).isFalse();
        assertThat(blank.matches("   ")).isFalse();
    }

    @Test
    void onlyTheExactConfiguredKeyMatches() {
        IntakeApiKey apiKey = new IntakeApiKey(KEY);

        assertThat(apiKey.isConfigured()).isTrue();
        assertThat(apiKey.matches(KEY)).isTrue();
        // Gli spazi ai bordi sono rumore dell'header: HTTP li ammette e non sono parte del segreto.
        assertThat(apiKey.matches("  " + KEY + " ")).isTrue();
        // Un prefisso giusto non basta, nemmeno di un carattere in meno o in più.
        assertThat(apiKey.matches(KEY + "x")).isFalse();
        assertThat(apiKey.matches(KEY.substring(0, KEY.length() - 1))).isFalse();
        assertThat(apiKey.matches(KEY.toUpperCase(java.util.Locale.ROOT))).isFalse();
        assertThat(apiKey.matches("")).isFalse();
        assertThat(apiKey.matches(null)).isFalse();
    }
}
