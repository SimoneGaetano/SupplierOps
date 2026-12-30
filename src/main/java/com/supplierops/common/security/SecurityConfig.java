package com.supplierops.common.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.supplierops.common.error.ApiErrorCode;
import com.supplierops.common.error.ProblemResponseWriter;

import tools.jackson.databind.json.JsonMapper;

/**
 * Configurazione di sicurezza: resource server JWT, regole di autorizzazione e primitive.
 *
 * <p>Scelte principali:</p>
 * <ul>
 *   <li>due catene: la catena dell'API ({@code /api/**} e il resto) è senza sessione HTTP
 *       ({@code STATELESS}) e con CSRF disattivato, perché l'autenticazione viaggia nell'header
 *       {@code Authorization: Bearer} e non in un cookie; la catena della sessione web
 *       ({@code /api/v1/auth/web/**}) ha il refresh in cookie {@code HttpOnly} e quindi CSRF a
 *       doppio invio su refresh e logout;</li>
 *   <li>gli access token sono JWT HS256 firmati con il segreto obbligatorio
 *       {@code SUPPLIEROPS_JWT_SECRET}; il decoder verifica firma, scadenza, issuer e audience;</li>
 *   <li>i ruoli arrivano dal claim {@code roles} e diventano authorities {@code ROLE_<nome>};</li>
 *   <li>i file della SPA (GET fuori da API, actuator e documentazione) sono pubblici: è la pagina
 *       che chiede le credenziali, non il server a proteggere l'HTML;</li>
 *   <li>401 e 403 dei filtri sono scritti in {@code ProblemDetail} dalle classi dedicate.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties({SecurityProperties.class, LoginRateLimitProperties.class,
        WebAuthProperties.class})
public class SecurityConfig {

    /** Soglia minima consigliata per HMAC-SHA256: 256 bit. */
    private static final int MIN_SECRET_BYTES = 32;

    /** Fattore BCrypt: 12 è il compromesso scelto tra costo di verifica e resistenza a brute force. */
    private static final int BCRYPT_STRENGTH = 12;

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Chiave HMAC derivata dal segreto esterno. Il valore non viene mai loggato né salvato:
     * se manca o è troppo corto l'applicazione non parte, invece di firmare token deboli.
     */
    @Bean
    SecretKey jwtSecretKey(SecurityProperties properties) {
        String secret = properties.jwt() == null ? null : properties.jwt().secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("""
                    SUPPLIEROPS_JWT_SECRET non impostata.
                    Definire un segreto casuale di almeno 32 byte nelle variabili d'ambiente
                    o nel file .env locale (vedi .env.example).""");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "SUPPLIEROPS_JWT_SECRET troppo corta: servono almeno " + MIN_SECRET_BYTES
                            + " byte per HS256 (ricevuti " + secretBytes.length + ")");
        }
        return new SecretKeySpec(secretBytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSecretKey).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey, SecurityProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(List.of(
                new JwtTimestampValidator(properties.clockSkew()),
                new JwtClaimValidator<String>("iss", properties.jwt().issuer()::equals),
                new AudienceValidator(properties.jwt().audience()))));
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    /**
     * Token CSRF a doppio invio: cookie {@code XSRF-TOKEN} leggibile dal client (non
     * {@code HttpOnly}) e header {@code X-XSRF-TOKEN} con lo stesso valore. Il percorso è la radice,
     * così il cookie accompagna tutte le rotte della SPA; {@code SameSite=Strict} lo tiene fuori
     * dalle navigazioni che arrivano da altri siti.
     */
    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> cookie.sameSite("Strict"));
        return repository;
    }

    /**
     * Catena della sessione web: vale solo per {@code /api/v1/auth/web/**}.
     *
     * <p>Qui il refresh token vive in un cookie, quindi serve la protezione CSRF: login e bootstrap
     * del token sono esenti (al login il cookie CSRF non esiste ancora), refresh e logout la
     * pretendono. Il token mancante o errato risponde {@code 403 invalid_csrf_token} prima del
     * controller; gli endpoint normali dell'API non passano da questa catena e continuano a
     * rispondere {@code 401} quando l'access token manca o è scaduto.</p>
     */
    @Bean
    @Order(1)
    SecurityFilterChain webAuthSecurityFilterChain(HttpSecurity http,
                                                   CsrfTokenRepository csrfTokenRepository,
                                                   JsonAccessDeniedHandler accessDeniedHandler,
                                                   JsonAuthenticationEntryPoint authenticationEntryPoint,
                                                   LoginAttemptLimiter loginAttemptLimiter,
                                                   LoginRateLimitProperties loginRateLimitProperties,
                                                   ProblemResponseWriter problemResponseWriter,
                                                   JsonMapper jsonMapper) throws Exception {
        AccessDeniedHandler csrfAwareHandler = (request, response, exception) -> {
            if (exception instanceof CsrfException) {
                problemResponseWriter.write(request, response, HttpStatus.FORBIDDEN,
                        ApiErrorCode.INVALID_CSRF_TOKEN, "Token CSRF assente o non valido");
            } else {
                accessDeniedHandler.handle(request, response, exception);
            }
        };
        http
                .securityMatcher("/api/v1/auth/web/**")
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
                        .ignoringRequestMatchers("/api/v1/auth/web/login"))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Anche il login web passa dal rate limit del login: è lo stesso tentativo di indovinare
                // una password, con un altro ingresso.
                .addFilterBefore(new LoginRateLimitFilter(loginAttemptLimiter, problemResponseWriter,
                                jsonMapper, loginRateLimitProperties),
                        UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(csrfAwareHandler));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            JsonAuthenticationEntryPoint authenticationEntryPoint,
                                            JsonAccessDeniedHandler accessDeniedHandler,
                                            JwtAuthenticationConverter jwtAuthenticationConverter,
                                            LoginAttemptLimiter loginAttemptLimiter,
                                            ProblemResponseWriter problemResponseWriter,
                                            JsonMapper jsonMapper,
                                            LoginRateLimitProperties loginRateLimitProperties) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Il rate limit del login deve precedere qualunque lavoro di autenticazione.
                .addFilterBefore(new LoginRateLimitFilter(loginAttemptLimiter, problemResponseWriter,
                                jsonMapper, loginRateLimitProperties),
                        UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(authorize -> authorize
                        // Login, refresh e logout sono gli ingressi senza access token: il logout
                        // è autenticato dal refresh token nel corpo. health/info restano pubblici
                        // per il monitoraggio ma senza dettagli dei componenti.
                        .requestMatchers("/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout")
                        .permitAll()
                        // La descrizione OpenAPI e Swagger UI sono documentazione dell'API pubblica:
                        // non richiedono un token per essere lette. Quando springdoc è spento queste
                        // rotte non esistono e rispondono 404.
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        // Intake da documento: non è un utente e non porta un token. La credenziale
                        // è una chiave API dedicata, verificata in tempo costante dal filtro
                        // dell'endpoint, che risponde 401/403/429 prima di arrivare qui. Per la
                        // catena di sicurezza la rotta è quindi pubblica: se lo dicesse in altro
                        // modo, la pipeline dovrebbe autenticarsi come una persona, che è
                        // esattamente ciò che non deve accadere. La regola vale per il solo
                        // POST /api/v1/intake/offers: qualunque altra rotta sotto /api/v1/intake
                        // segue le regole normali (il ponte qui sotto).
                        .requestMatchers(HttpMethod.POST, "/api/v1/intake/offers").permitAll()
                        // Ponte della sezione locale «Intake da PDF»: la chiama l'interfaccia web
                        // con il token dell'utente in memoria. Lo stato lo legge qualunque utente
                        // autenticato (serve a decidere se mostrare la sezione attiva o oscurata);
                        // l'invio del documento spetta a chi può creare offerte, mentre VIEWER e
                        // ADMIN restano in sola lettura.
                        // Assistente in sola lettura: stato e domanda sono per qualunque utente
                        // autenticato (legge con i propri permessi e il proprio ambito), senza ruoli
                        // riservati. Non c'è alcuna rotta di scrittura presso il modulo.
                        .requestMatchers("/api/v1/assistant/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/intake/bridge").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/intake/bridge/offers")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        // L'area personale (profilo, cambio password, preferenze, sessioni) è
                        // self-service: va dichiarata prima della regola ADMIN su /api/v1/users/**,
                        // altrimenti un BUYER non potrebbe usarla.
                        .requestMatchers("/api/v1/users/me", "/api/v1/users/me/**").authenticated()
                        .requestMatchers("/api/v1/users/**").hasRole("ADMIN")
                        // File della SPA e sue rotte: sono GET fuori da API, actuator e documentazione.
                        // La pagina è pubblica (mostra il login), i dati no: ogni chiamata a /api/v1/**
                        // resta autenticata come prima.
                        .requestMatchers(request -> "GET".equalsIgnoreCase(request.getMethod())
                                && !request.getRequestURI().startsWith("/api/")
                                && !request.getRequestURI().startsWith("/actuator/")
                                && !request.getRequestURI().startsWith("/v3/api-docs")
                                && !request.getRequestURI().startsWith("/swagger-ui"))
                        .permitAll()
                        // Anagrafiche: la scrittura (creazione, modifica, cancellazione dei soli
                        // contatti) è riservata al procurement operativo. VIEWER e ADMIN leggono
                        // ma non scrivono: l'amministratore gestisce utenti e accessi, non i dati
                        // di dominio. Le letture ricadono nella regola authenticated() finale.
                        .requestMatchers(HttpMethod.POST, "/api/v1/suppliers/**", "/api/v1/products/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/suppliers/**", "/api/v1/products/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/suppliers/**", "/api/v1/products/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        // Richieste di offerta: creazione, composizione, invio, chiusura e
                        // annullamento sono operazioni di procurement. L'ambito "record propri"
                        // del buyer non si esprime qui ma nella query del service, perché
                        // richiede di sapere chi ha creato il documento.
                        .requestMatchers(HttpMethod.POST, "/api/v1/rfqs", "/api/v1/rfqs/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/rfqs", "/api/v1/rfqs/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        // Offerte: registrazione, composizione, presentazione, ritiro e selezione.
                        // La selezione vive sotto /api/v1/rfqs/{id}/selection ed è già coperta
                        // dalle regole qui sopra; l'ambito del buyer resta nella query del service.
                        .requestMatchers(HttpMethod.POST, "/api/v1/offers", "/api/v1/offers/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/offers", "/api/v1/offers/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        // Ordini: approvazione e rifiuto sono atti di supervisione e spettano al
                        // solo procurement manager, anche quando l'ordine l'ha creato un altro
                        // manager. Creazione, invio in approvazione e annullamento sono operazioni
                        // di procurement. Il divieto di approvare il proprio ordine non è
                        // esprimibile qui: richiede di sapere chi ha creato l'ordine, quindi vive
                        // nel service.
                        .requestMatchers(HttpMethod.POST, "/api/v1/orders/*/approve",
                                "/api/v1/orders/*/reject")
                        .hasRole("PROCUREMENT_MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/orders", "/api/v1/orders/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/orders/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        // Consegne e incidenti: registrare la merce arrivata e aprire o chiudere una
                        // contestazione sono operazioni di procurement. Le consegne e le aperture
                        // vivono sotto /api/v1/orders/** ed erano già coperte; qui si aggiungono le
                        // azioni sugli incidenti, che hanno una rotta propria. L'ambito del buyer
                        // resta nella query del service, che lo applica sull'ordine.
                        .requestMatchers(HttpMethod.POST, "/api/v1/incidents", "/api/v1/incidents/**")
                        .hasAnyRole("PROCUREMENT_MANAGER", "BUYER")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }
}
