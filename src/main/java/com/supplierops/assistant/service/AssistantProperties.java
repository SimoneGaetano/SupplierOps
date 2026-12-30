package com.supplierops.assistant.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametri dell'assistente, esterni alla logica e senza valori nel codice.
 *
 * <p>L'indirizzo del provider e la chiave vivono solo nelle variabili d'ambiente
 * ({@code SUPPLIEROPS_ASSISTANT_URL}, {@code SUPPLIEROPS_ASSISTANT_API_KEY}) e il nome del modello
 * in {@code SUPPLIEROPS_ASSISTANT_MODEL}: se l'indirizzo o il modello mancano, l'assistente è
 * <strong>spento</strong> ({@link #isConfigured()} falso), {@code GET /api/v1/assistant/status}
 * risponde {@code { "enabled": false }} e {@code POST /api/v1/assistant/chat} risponde {@code 503
 * assistant_not_configured}. La chiave è facoltativa perché un modello locale (Ollama) non la
 * chiede; nessuno dei tre valori arriva mai al browser.</p>
 *
 * <p>Il rate limit è proprio dell'assistente (per coppia IP + utente) e riusa le classi del login
 * con numeri separati: una domanda all'assistente costa una chiamata a un provider esterno, quindi
 * ha un tetto più basso di quello dei tentativi di login e più alto di quello dell'intake.</p>
 *
 * @param url indirizzo base del provider OpenAI-compatibile (es. {@code http://localhost:11434/v1})
 * @param apiKey chiave del provider; vuota è lecita per i modelli locali
 * @param model nome del modello; vuoto significa assistente spento
 * @param timeout attesa massima della risposta del provider (default 60 secondi)
 * @param maxSteps quanti passaggi modello → strumenti sono ammessi in un turno (default 4)
 * @param rateLimit limiti di frequenza dell'endpoint di chat
 */
@ConfigurationProperties(prefix = "supplierops.assistant")
public record AssistantProperties(String url, String apiKey, String model, Duration timeout,
                                  Integer maxSteps, RateLimit rateLimit) {

    /** Attesa di default della risposta del provider: un minuto. */
    static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(60);

    /** Passaggi ammessi in un turno: due giri di lettura più la risposta finale. */
    static final int DEFAULT_MAX_STEPS = 4;

    /** Venti domande al minuto per utente e IP. */
    private static final int DEFAULT_MAX_ATTEMPTS = 20;

    private static final Duration DEFAULT_WINDOW = Duration.ofMinutes(1);

    /** Percorso dell'API Chat Completions, identico per Groq, Gemini, OpenAI e Ollama. */
    private static final String COMPLETIONS_PATH = "/chat/completions";

    public AssistantProperties {
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            timeout = DEFAULT_TIMEOUT;
        }
        if (maxSteps == null || maxSteps <= 0) {
            maxSteps = DEFAULT_MAX_STEPS;
        }
        if (rateLimit == null) {
            rateLimit = new RateLimit(DEFAULT_MAX_ATTEMPTS, DEFAULT_WINDOW, false, 1);
        }
    }

    /**
     * True se l'assistente può rispondere: servono l'indirizzo del provider e il nome del modello.
     * Una stringa di soli spazi non è una configurazione: l'endpoint resta spento invece di
     * chiamare un indirizzo vuoto.
     */
    public boolean isConfigured() {
        return url != null && !url.isBlank() && model != null && !model.isBlank();
    }

    /** Modello configurato, ripulito dagli spazi esterni (mai {@code null} quando è configurato). */
    public String modelOrNull() {
        return model == null || model.isBlank() ? null : model.trim();
    }

    /** Chiave del provider, ripulita: {@code null} se assente (modello locale senza chiave). */
    public String apiKeyOrNull() {
        return apiKey == null || apiKey.isBlank() ? null : apiKey.trim();
    }

    /**
     * Indirizzo completo della chat: quello configurato più {@code /chat/completions}.
     *
     * <p>L'indirizzo si intende come <em>base</em> del provider ({@code https://host/openai/v1}):
     * il percorso lo aggiunge il client. Chi ha già in mano l'URL completo della chat non deve
     * duplicare il suffisso, quindi un indirizzo che finisce già per {@code /chat/completions}
     * viene usato così com'è.</p>
     */
    public String completionsEndpoint() {
        String base = url == null ? "" : url.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base.endsWith(COMPLETIONS_PATH) ? base : base + COMPLETIONS_PATH;
    }

    /**
     * Finestra fissa del rate limit della chat.
     *
     * @param maxAttempts domande ammesse per coppia IP + utente nella finestra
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
