package com.supplierops.intake.web;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import com.supplierops.common.error.ApiErrorCode;
import com.supplierops.common.error.ProblemResponseWriter;
import com.supplierops.common.security.ClientIpResolver;
import com.supplierops.common.security.LoginAttemptLimiter;
import com.supplierops.common.security.LoginRateLimitProperties;
import com.supplierops.intake.service.IntakeProperties;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Guardia dell'endpoint di intake: chiave API, rate limit e chiave di idempotenza.
 *
 * <p>L'endpoint non usa un token utente: la pipeline non è una persona e non deve portare i
 * permessi di un buyer. La credenziale è una chiave dedicata nell'header {@code X-Intake-Key},
 * valida solo su questo percorso. Il filtro sta davanti alla catena di sicurezza e risponde prima
 * di qualunque altro lavoro:</p>
 * <ul>
 *   <li>{@code 503} se il server non ha una chiave configurata: meglio un endpoint spento che uno
 *       che accetta chiunque;</li>
 *   <li>{@code 429} con {@code Retry-After} se l'IP ha esaurito le chiamate della finestra — il
 *       limite è proprio dell'endpoint, con le stesse classi di quello del login ma numeri
 *       separati, perché un documento arriva quando arriva;</li>
 *   <li>{@code 401} se la chiave manca, {@code 403} se è sbagliata: due risposte diverse perché
 *       sono due situazioni diverse per chi integra (header dimenticato oppure valore sbagliato);</li>
 *   <li>{@code 400} se manca {@code Idempotency-Key} o è troppo lunga: senza chiave di idempotenza
 *       un retry creerebbe un duplicato, quindi la chiamata non parte.</li>
 * </ul>
 *
 * <p>Non legge il corpo: la validazione dei dati è del controller e del service, che devono poter
 * elencare <em>tutti</em> i problemi. Il {@code Content-Type} lo verifica Spring MVC, che risponde
 * {@code 415} con lo stesso formato di errore.</p>
 */
public class IntakeSecurityFilter extends OncePerRequestFilter {

    /** Percorso servito: la chiave vale solo qui. */
    static final String INTAKE_PATH = "/api/v1/intake/offers";

    /** Chiave API della pipeline, confrontata in tempo costante. */
    public static final String API_KEY_HEADER = "X-Intake-Key";

    /** Chiave di idempotenza: nel workflow è l'hash SHA-256 del documento (64 caratteri). */
    public static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    /** Lunghezza massima accettata: coincide con {@code offer.intake_reference varchar(64)}. */
    static final int MAX_IDEMPOTENCY_KEY_LENGTH = 64;

    private final IntakeApiKey apiKey;
    private final LoginAttemptLimiter limiter;
    private final ProblemResponseWriter responseWriter;
    private final IntakeProperties properties;

    public IntakeSecurityFilter(IntakeProperties properties, ProblemResponseWriter responseWriter,
                                Clock clock) {
        this.properties = properties;
        this.responseWriter = responseWriter;
        this.apiKey = new IntakeApiKey(properties.apiKey());
        // Stesse classi del rate limit del login, con i numeri dell'intake: il contatore è in
        // memoria e per IP, perché qui non esiste un'email da proteggere.
        this.limiter = new LoginAttemptLimiter(clock, new LoginRateLimitProperties(
                properties.rateLimit().maxAttempts(), properties.rateLimit().window(),
                properties.rateLimit().trustForwardedFor(),
                properties.rateLimit().trustedProxyCount()));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !("POST".equalsIgnoreCase(request.getMethod()) && INTAKE_PATH.equals(path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!apiKey.isConfigured()) {
            responseWriter.write(request, response, HttpStatus.SERVICE_UNAVAILABLE,
                    ApiErrorCode.INTAKE_NOT_CONFIGURED,
                    "Endpoint di intake non configurato: manca la chiave dell'endpoint");
            return;
        }

        String ipAddress = ClientIpResolver.resolve(request,
                properties.rateLimit().trustForwardedFor(),
                properties.rateLimit().trustedProxyCount());
        Optional<Duration> retryAfter = limiter.tryAcquire(ipAddress, "");
        if (retryAfter.isPresent()) {
            response.setHeader(HttpHeaders.RETRY_AFTER,
                    Long.toString(retryAfterSeconds(retryAfter.get())));
            responseWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS,
                    ApiErrorCode.TOO_MANY_ATTEMPTS,
                    "Troppe chiamate all'endpoint di intake. Riprovare più tardi.");
            return;
        }

        String providedKey = request.getHeader(API_KEY_HEADER);
        if (providedKey == null || providedKey.isBlank()) {
            responseWriter.write(request, response, HttpStatus.UNAUTHORIZED,
                    ApiErrorCode.UNAUTHORIZED,
                    "Chiave dell'endpoint di intake mancante: header " + API_KEY_HEADER
                            + " obbligatorio");
            return;
        }
        if (!apiKey.matches(providedKey)) {
            responseWriter.write(request, response, HttpStatus.FORBIDDEN,
                    ApiErrorCode.ACCESS_DENIED,
                    "Chiave dell'endpoint di intake non valida");
            return;
        }

        String idempotencyKey = request.getHeader(IDEMPOTENCY_HEADER);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            responseWriter.write(request, response, HttpStatus.BAD_REQUEST,
                    ApiErrorCode.VALIDATION_FAILED,
                    "Chiave di idempotenza mancante: header " + IDEMPOTENCY_HEADER
                            + " obbligatorio");
            return;
        }
        if (idempotencyKey.trim().length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            responseWriter.write(request, response, HttpStatus.BAD_REQUEST,
                    ApiErrorCode.VALIDATION_FAILED,
                    "Chiave di idempotenza troppo lunga: al massimo "
                            + MAX_IDEMPOTENCY_KEY_LENGTH + " caratteri");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static long retryAfterSeconds(Duration duration) {
        return Math.max(1, (duration.toMillis() + 999) / 1000);
    }
}
