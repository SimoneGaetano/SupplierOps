package com.supplierops.assistant.web;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.supplierops.assistant.service.AssistantProperties;
import com.supplierops.common.error.TooManyAttemptsException;
import com.supplierops.common.security.ClientIpResolver;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.security.LoginAttemptLimiter;
import com.supplierops.common.security.LoginRateLimitProperties;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Rate limit della chat dell'assistente: proprio, per coppia IP + utente.
 *
 * <p>Riutilizza le classi del limite di login (stessa finestra fissa, stesso contatore in memoria)
 * con numeri separati: qui il contatore è per utente, non per email, perché una domanda all'assistente
 * costa una chiamata a un provider esterno e va tettata per persona. Il controllo sta nel controller
 * e non in un filtro perché serve l'utente autenticato, che il filtro di sicurezza non ha ancora
 * risolto quando gira: il controller ha già il {@code Jwt} in mano.</p>
 *
 * <p>Il contatore vive nel processo e si azzera al riavvio: con una sola istanza è il
 * compromesso dichiarato, lo stesso degli altri limiti in memoria.</p>
 */
@Component
public class AssistantRateLimiter {

    private final AssistantProperties.RateLimit properties;
    private final LoginAttemptLimiter limiter;

    public AssistantRateLimiter(Clock clock, AssistantProperties assistantProperties) {
        this.properties = assistantProperties.rateLimit();
        this.limiter = new LoginAttemptLimiter(clock, new LoginRateLimitProperties(
                properties.maxAttempts(), properties.window(), properties.trustForwardedFor(),
                properties.trustedProxyCount()));
    }

    /**
     * Registra una domanda e blocca l'utente se ha esaurito la finestra.
     *
     * @param request richiesta HTTP, per risolvere l'indirizzo del client
     * @param actor utente autenticato: il limite è per persona, non per server
     * @throws TooManyAttemptsException {@code 429} con {@code Retry-After} se la finestra è piena
     */
    public void acquire(HttpServletRequest request, CurrentActor actor) {
        String ipAddress = ClientIpResolver.resolve(request, properties.trustForwardedFor(),
                properties.trustedProxyCount());
        Optional<Duration> retryAfter = limiter.tryAcquire(ipAddress, actor.id().toString());
        if (retryAfter.isPresent()) {
            throw new TooManyAttemptsException(retryAfter.get(),
                    "Troppe domande all'assistente in poco tempo: riprovare più tardi");
        }
    }
}
