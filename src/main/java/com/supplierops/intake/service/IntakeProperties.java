package com.supplierops.intake.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametri dell'endpoint di intake, esterni alla logica e senza valori nel codice.
 *
 * <p>La chiave API arriva da variabile d'ambiente ({@code SUPPLIEROPS_INTAKE_API_KEY}) e vive solo
 * lì: se manca, l'endpoint risponde {@code 503} invece di accettare chiamate senza credenziale.
 * Non è un segreto da distribuire: si revoca cambiando la variabile e riavviando, senza toccare
 * utenti o ruoli.</p>
 *
 * <p>Il rate limit è proprio dell'endpoint e conta per IP: è separato da quello del login perché i
 * due hanno profili di traffico diversi — un documento arriva quando arriva, mentre i tentativi di
 * login sono rapidi e ripetuti. Le classi del limite sono le stesse; cambiano solo i numeri.</p>
 *
 * @param apiKey chiave attesa nell'header {@code X-Intake-Key}; vuota significa endpoint spento
 * @param rateLimit limiti di frequenza dell'endpoint
 */
@ConfigurationProperties(prefix = "supplierops.intake")
public record IntakeProperties(String apiKey, RateLimit rateLimit) {

    /** Limite di default quando la sezione non è configurata: trenta chiamate al minuto per IP. */
    private static final int DEFAULT_MAX_ATTEMPTS = 30;

    private static final Duration DEFAULT_WINDOW = Duration.ofMinutes(1);

    public IntakeProperties {
        if (rateLimit == null) {
            rateLimit = new RateLimit(DEFAULT_MAX_ATTEMPTS, DEFAULT_WINDOW, false, 1);
        }
    }

    /**
     * True se la chiave dell'endpoint è configurata.
     *
     * <p>Una chiave vuota o di soli spazi non è una chiave: l'endpoint non deve diventare pubblico
     * per un file di configurazione incompleto.</p>
     */
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Finestra fissa del rate limit dell'endpoint.
     *
     * @param maxAttempts chiamate ammesse per IP nella finestra
     * @param window durata della finestra
     * @param trustForwardedFor se leggere {@code X-Forwarded-For} invece dell'IP del socket
     * @param trustedProxyCount numero di proxy fidati davanti all'applicazione
     */
    public record RateLimit(int maxAttempts, Duration window, boolean trustForwardedFor,
                            int trustedProxyCount) {

        public RateLimit {
            if (maxAttempts <= 0) {
                maxAttempts = DEFAULT_MAX_ATTEMPTS;
            }
            if (window == null || window.isNegative() || window.isZero()) {
                window = DEFAULT_WINDOW;
            }
            if (trustedProxyCount <= 0) {
                trustedProxyCount = 1;
            }
        }
    }
}
