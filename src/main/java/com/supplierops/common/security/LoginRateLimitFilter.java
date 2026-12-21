package com.supplierops.common.security;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import com.supplierops.common.error.ApiErrorCode;
import com.supplierops.common.error.ProblemResponseWriter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ReadListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Applica {@link LoginAttemptLimiter} alla {@code POST /api/v1/auth/login} e al login web
 * ({@code POST /api/v1/auth/web/login}).
 *
 * <p>I due ingressi condividono lo stesso contatore per coppia IP+email: sono lo stesso tentativo
 * di indovinare una password. Il filtro sta nella catena di sicurezza, davanti
 * all'autenticazione. Per conoscere l'email deve leggere il corpo della richiesta, che il
 * controller dovrà leggere di nuovo: il corpo viene quindi copiato in memoria e la richiesta
 * proseguire nella catena con un wrapper che lo rende rileggibile. Il filtro non registra mai la
 * password.</p>
 *
 * <p>La risposta di blocco è un {@code ProblemDetail} con codice stabile e header
 * {@code Retry-After} in secondi, come previsto per un 429.</p>
 */
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> LOGIN_PATHS =
            Set.of("/api/v1/auth/login", "/api/v1/auth/web/login");

    private final LoginAttemptLimiter limiter;
    private final ProblemResponseWriter responseWriter;
    private final JsonMapper jsonMapper;
    private final LoginRateLimitProperties properties;

    public LoginRateLimitFilter(LoginAttemptLimiter limiter, ProblemResponseWriter responseWriter,
                                JsonMapper jsonMapper, LoginRateLimitProperties properties) {
        this.limiter = limiter;
        this.responseWriter = responseWriter;
        this.jsonMapper = jsonMapper;
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !("POST".equalsIgnoreCase(request.getMethod()) && LOGIN_PATHS.contains(path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        byte[] body = request.getInputStream().readAllBytes();
        String email = emailOf(body);
        String ipAddress = ClientIpResolver.resolve(request, properties.trustForwardedFor(),
                properties.trustedProxyCount());

        Optional<Duration> retryAfter = limiter.tryAcquire(ipAddress, email);
        if (retryAfter.isPresent()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds(retryAfter.get())));
            responseWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS,
                    ApiErrorCode.TOO_MANY_ATTEMPTS,
                    "Troppi tentativi di accesso. Riprovare più tardi.");
            return;
        }

        filterChain.doFilter(new CachedBodyRequest(request, body), response);
        if (response.getStatus() < 400) {
            limiter.reset(ipAddress, email);
        }
    }

    private String emailOf(byte[] body) {
        if (body.length == 0) {
            return "";
        }
        try {
            JsonNode email = jsonMapper.readTree(body).get("email");
            return email == null || email.isNull() ? "" : email.asString();
        } catch (RuntimeException exception) {
            // Un corpo malformato resta un 400 del controller: qui non deve diventare un 500.
            return "";
        }
    }

    private static long retryAfterSeconds(Duration duration) {
        return Math.max(1, (duration.toMillis() + 999) / 1000);
    }

    /**
     * Richiesta con il corpo già letto: ogni chiamata a {@code getInputStream()} riparte
     * dall'inizio, quindi il controller vede esattamente il JSON inviato dal client.
     */
    private static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;
        private final Charset charset;

        private CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body.clone();
            String encoding = request.getCharacterEncoding();
            this.charset = encoding == null ? StandardCharsets.UTF_8 : Charset.forName(encoding);
        }

        @Override
        public ServletInputStream getInputStream() {
            return new CachedBodyInputStream(new ByteArrayInputStream(body));
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), charset));
        }
    }

    private static final class CachedBodyInputStream extends ServletInputStream {

        private final ByteArrayInputStream delegate;

        private CachedBodyInputStream(ByteArrayInputStream delegate) {
            this.delegate = delegate;
        }

        @Override
        public int read() {
            return delegate.read();
        }

        @Override
        public boolean isFinished() {
            return delegate.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(ReadListener readListener) {
            // Lettura sincrona: il contenitore non deve registrare callback asincroni.
        }
    }
}
