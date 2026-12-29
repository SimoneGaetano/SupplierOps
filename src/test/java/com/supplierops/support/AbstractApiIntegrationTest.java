package com.supplierops.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;
import com.supplierops.user.repository.AppUserRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base dei test API: applicazione su porta casuale, PostgreSQL 18 reale e client HTTP JDK.
 *
 * <p>Le richieste passano da HTTP vero, quindi attraversano l'intera catena di filtri di sicurezza:
 * è l'unico modo per verificare davvero che i 401/403 dei filtri siano JSON e non pagine di default.
 * Il container è un singleton di JVM avviato nello static initializer, <strong>non</strong> gestito
 * dal lifecycle per classe di {@code @Testcontainers}: con più classi di test un container fermato
 * dopo la prima classe lascerebbe i contesti Spring in cache con un datasource morto. Lo stop finale
 * lo fa Ryuk.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(SpringExtension.class)
public abstract class AbstractApiIntegrationTest {

    /** Stessa major di sviluppo, test e demo. */
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));

    static {
        POSTGRES.start();
    }

    protected static final String DEFAULT_PASSWORD = "password-di-test-lunga";
    protected static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * "Oggi" secondo l'orologio dell'<strong>applicazione</strong>, non della macchina.
     *
     * <p>L'applicazione legge le date di calendario con {@code BusinessClock}, che di default usa
     * {@code UTC} ({@code supplierops.business-zone}): il suo "oggi" è la data UTC. Un test che
     * prendesse la data dal fuso locale invece che dall'orologio dell'applicazione ragionerebbe su
     * un giorno diverso per tutta la finestra in cui i due fusi non coincidono — in Italia fra
     * mezzanotte e le una — e vedrebbe "ieri" dove il server vede "oggi". La costante è una sola per
     * tutte le classi di test: così i documenti dei test e le scadenze del server parlano della
     * stessa data.</p>
     */
    protected static final LocalDate TODAY = LocalDate.now(Clock.systemUTC());

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    protected AppUserRepository userRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    /**
     * Un TRUNCATE unico su tutte le tabelle tocca l'intero schema in un solo comando: l'ordine non
     * conta, perché PostgreSQL valida le foreign key alla fine della singola istruzione. Senza le
     * tabelle nuove i test si influenzerebbero a vicenda (anagrafiche, richieste di offerta e
     * righe resterebbero tra una classe e l'altra).
     */
    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("""
                truncate table user_preferences, refresh_token, user_roles, app_user,
                               incident,
                               delivery_line, delivery,
                               purchase_order_line, purchase_order,
                               offer_line, offer,
                               rfq_line, rfq_invited_supplier, rfq,
                               supplier_contact, supplier, product
                """);
    }

    protected AppUser createUser(String email, UserRole... roles) {
        return createUser(email, true, roles);
    }

    protected AppUser createUser(String email, boolean active, UserRole... roles) {
        AppUser user = new AppUser(email.toLowerCase(java.util.Locale.ROOT),
                passwordEncoder.encode(DEFAULT_PASSWORD), "Utente " + email, java.util.List.of(roles));
        user.setActive(active);
        return userRepository.save(user);
    }

    protected ApiResponse login(String email, String password) {
        return post("/api/v1/auth/login", body(Map.of("email", email, "password", password)), null);
    }

    /** Crea un utente con i ruoli indicati e ne restituisce un access token valido. */
    protected String loginAs(String email, UserRole... roles) {
        createUser(email, roles);
        return loginAndGetAccessToken(email);
    }

    protected String loginAndGetAccessToken(String email) {
        ApiResponse response = login(email, DEFAULT_PASSWORD);
        if (response.status() != 200) {
            throw new IllegalStateException("Login fallito per " + email + ": " + response.body());
        }
        return response.json().get("accessToken").asString();
    }

    protected ApiResponse get(String path, String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path)).GET();
        return send(authorize(builder, bearerToken));
    }

    protected ApiResponse post(String path, String jsonBody, String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        return send(authorize(builder, bearerToken));
    }

    protected ApiResponse put(String path, String jsonBody, String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        return send(authorize(builder, bearerToken));
    }

    protected ApiResponse patch(String path, String jsonBody, String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        return send(authorize(builder, bearerToken));
    }

    protected ApiResponse delete(String path, String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path)).DELETE();
        return send(authorize(builder, bearerToken));
    }

    /**
     * Richiesta generica: utile per le matrici di sicurezza (molti metodi e percorsi) e per i casi
     * che devono inviare un {@code Content-Type} diverso da JSON. Con corpo {@code null} la
     * richiesta non ha body.
     */
    protected ApiResponse request(String method, String path, String jsonBody, String bearerToken) {
        return request(method, path, jsonBody, "application/json", bearerToken);
    }

    protected ApiResponse request(String method, String path, String jsonBody, String contentType,
                                  String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path));
        if (jsonBody == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", contentType)
                    .method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        }
        return send(authorize(builder, bearerToken));
    }

    protected String body(Object value) {
        return JSON.writeValueAsString(value);
    }

    /**
     * Richiesta con header arbitrari, senza token.
     *
     * <p>Serve all'endpoint di intake, che non usa il token utente ma una chiave API propria, e ai
     * casi che devono inviare un {@code Content-Type} diverso da JSON. Il {@code Content-Type} va
     * indicato negli header quando il corpo è presente; se manca viene aggiunto quello JSON.</p>
     */
    protected ApiResponse requestWithHeaders(String method, String path, String jsonBody,
                                             Map<String, String> headers) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path));
        headers.forEach(builder::header);
        if (jsonBody == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            boolean declaresContentType = headers.keySet().stream()
                    .anyMatch(name -> name.equalsIgnoreCase("Content-Type"));
            if (!declaresContentType) {
                builder.header("Content-Type", "application/json");
            }
            builder.method(method,
                    HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        }
        return send(builder);
    }

    /**
     * Richiesta multipart con un solo file, come la fa il browser dalla sezione «Intake da PDF».
     *
     * <p>Il corpo viene composto a mano con un boundary casuale: niente librerie di test HTTP,
     * così la richiesta attraversa esattamente la stessa catena di un caricamento vero (filtri di
     * sicurezza, parser multipart di Spring, controller).</p>
     */
    protected ApiResponse uploadFile(String path, String partName, String fileName, byte[] content,
                                     String bearerToken) {
        String boundary = "----supplierops-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try {
            body.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.US_ASCII));
            body.write(("Content-Disposition: form-data; name=\"" + partName + "\"; filename=\""
                    + fileName + "\"\r\n").getBytes(StandardCharsets.UTF_8));
            body.write("Content-Type: application/pdf\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            body.write(content);
            body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        } catch (IOException exception) {
            throw new IllegalStateException("Composizione della richiesta multipart fallita", exception);
        }
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
        return send(authorize(builder, bearerToken));
    }

    /**
     * Campo {@code detail} di un {@code ProblemDetail}, con un messaggio utile se manca.
     *
     * <p>Leggere il corpo di una risposta senza aver verificato che sia davvero un problema produce
     * un {@code NullPointerException} che non dice nulla sul difetto: qui l'errore riporta status e
     * corpo, così una risposta inattesa si riconosce subito. Va usato <strong>dopo</strong> le
     * asserzioni su status e {@code code}.</p>
     */
    protected static String detailOf(ApiResponse response) {
        JsonNode detail = response.json().get("detail");
        assertThat(detail)
                .as("campo 'detail' assente nella risposta %s: %s", response.status(), response.body())
                .isNotNull();
        return detail.asString();
    }

    protected JsonNode parse(String json) {
        return JSON.readTree(json);
    }

    private HttpRequest.Builder authorize(HttpRequest.Builder builder, String bearerToken) {
        return bearerToken == null ? builder : builder.header("Authorization", "Bearer " + bearerToken);
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private ApiResponse send(HttpRequest.Builder builder) {
        try {
            HttpResponse<String> response =
                    httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new ApiResponse(response.statusCode(),
                    response.headers().firstValue("Content-Type").orElse(""),
                    response.headers(), response.body());
        } catch (IOException exception) {
            throw new IllegalStateException("Errore di trasporto HTTP", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Richiesta HTTP interrotta", exception);
        }
    }

    /** Risposta HTTP così com'è arrivata: status, content type, header e corpo testuale. */
    protected record ApiResponse(int status, String contentType, HttpHeaders headers, String body) {

        public boolean isProblemJson() {
            return contentType != null && contentType.startsWith("application/problem+json");
        }

        public JsonNode json() {
            return JSON.readTree(body);
        }

        public String code() {
            return json().get("code").asString();
        }

        /** Valore di un header di risposta (es. {@code Location}); {@code null} se assente. */
        public String header(String name) {
            return headers.firstValue(name).orElse(null);
        }
    }
}
