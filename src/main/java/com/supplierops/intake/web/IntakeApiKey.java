package com.supplierops.intake.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Confronto della chiave API dell'endpoint di intake.
 *
 * <p>Il valore atteso arriva solo da variabile d'ambiente. Il confronto usa
 * {@link MessageDigest#isEqual(byte[], byte[])}: è l'operazione che Java offre per confrontare due
 * segreti senza interrompersi al primo byte diverso. Un {@code equals} fra stringhe esce appena
 * trova una differenza, e quella differenza misurabile è la base degli attacchi a tempo: con una
 * chiave abbastanza lunga si può indovinarla un carattere per volta.</p>
 *
 * <p>Una chiave non configurata non è una chiave vuota: {@link #isConfigured()} lo dice e
 * l'endpoint risponde {@code 503}, invece di accettare chiamate senza credenziale perché una
 * variabile d'ambiente manca.</p>
 */
public final class IntakeApiKey {

    private final byte[] expected;

    /**
     * @param configuredKey valore della variabile d'ambiente; {@code null} o vuoto significa
     *     endpoint non configurato
     */
    public IntakeApiKey(String configuredKey) {
        this.expected = configuredKey == null || configuredKey.isBlank()
                ? null
                : configuredKey.trim().getBytes(StandardCharsets.UTF_8);
    }

    public boolean isConfigured() {
        return expected != null;
    }

    /**
     * @param providedKey valore dell'header {@code X-Intake-Key}
     * @return {@code true} solo se la chiave è configurata e coincide, byte per byte
     */
    public boolean matches(String providedKey) {
        if (expected == null || providedKey == null) {
            return false;
        }
        return MessageDigest.isEqual(expected, providedKey.trim().getBytes(StandardCharsets.UTF_8));
    }
}
