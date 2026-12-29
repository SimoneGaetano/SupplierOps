package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;

/**
 * Ponte della sezione «Intake da PDF»: al posto di n8n c'è un server HTTP locale efimero,
 * avviato in-process su una porta libera.
 *
 * <p>Nessuna rete esterna e nessuna attesa: il server risponde con il JSON preparato dal test e
 * registra l'ultima richiesta (metodo, percorso, Content-Type, corpo). Si verifica così che il
 * documento arrivi a n8n come multipart con la parte {@code documento} e che un file rifiutato non
 * produca alcuna chiamata.</p>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IntakeBridgeApiTest extends AbstractApiIntegrationTest {

    private static final String WEBHOOK_PATH = "/webhook-test/intake-offerta-webhook";
    private static final UUID OFFER_ID = UUID.fromString("f790af6f-1111-4111-8111-111111111111");

    private static final HttpServer WEBHOOK = startWebhook();
    private static final AtomicReference<String> RESPONSE_BODY = new AtomicReference<>("");
    private static final AtomicReference<Captured> LAST_REQUEST = new AtomicReference<>();

    private Map<UserRole, String> tokens;

    @DynamicPropertySource
    static void webhookUrl(DynamicPropertyRegistry registry) {
        registry.add("supplierops.intake.bridge.webhook-url",
                () -> "http://127.0.0.1:" + WEBHOOK.getAddress().getPort() + WEBHOOK_PATH);
    }

    @AfterAll
    static void stopWebhook() {
        WEBHOOK.stop(0);
    }

    @BeforeAll
    void login() {
        tokens = Map.of(
                UserRole.BUYER, loginAs("bridge-buyer@example.com", UserRole.BUYER),
                UserRole.PROCUREMENT_MANAGER,
                loginAs("bridge-pm@example.com", UserRole.PROCUREMENT_MANAGER),
                UserRole.VIEWER, loginAs("bridge-viewer@example.com", UserRole.VIEWER),
                UserRole.ADMIN, loginAs("bridge-admin@example.com", UserRole.ADMIN));
    }

    @BeforeEach
    void resetWebhook() {
        RESPONSE_BODY.set("");
        LAST_REQUEST.set(null);
    }

    @Test
    void bridgeIsEnabledAndForwardsThePdfAsMultipart() {
        RESPONSE_BODY.set(created("CREATED"));

        ApiResponse status = get("/api/v1/intake/bridge", tokens.get(UserRole.BUYER));
        assertThat(status.status()).isEqualTo(200);
        assertThat(status.json().get("enabled").asBoolean()).isTrue();

        ApiResponse response = upload(pdf("campione-01"), tokens.get(UserRole.BUYER));

        assertThat(response.status()).as(response.body()).isEqualTo(201);
        JsonNode json = response.json();
        assertThat(json.get("offerId").asString()).isEqualTo(OFFER_ID.toString());
        assertThat(json.get("status").asString()).isEqualTo("DRAFT");
        assertThat(json.get("source").asString()).isEqualTo("INTAKE");
        assertThat(json.get("rfqNumber").asString()).isEqualTo("RFQ-2026-000002");
        assertThat(json.get("supplierVatNumber").asString()).isEqualTo("IT11111111111");
        assertThat(json.get("lineCount").asInt()).isEqualTo(4);
        // La risposta al browser non contiene indirizzi interni né chiavi.
        assertThat(response.body()).doesNotContain("127.0.0.1").doesNotContain("webhook")
                .doesNotContain("X-Intake-Key");

        Captured captured = LAST_REQUEST.get();
        assertThat(captured).isNotNull();
        assertThat(captured.method()).isEqualTo("POST");
        assertThat(captured.path()).isEqualTo(WEBHOOK_PATH);
        assertThat(captured.contentType()).startsWith("multipart/form-data").contains("boundary=");
        assertThat(captured.body()).contains("name=\"documento\"")
                .contains("filename=\"documento.pdf\"").contains("%PDF-1.4").contains("campione-01");
    }

    @Test
    void aReplayedDocumentReturns200WithTheSameDraft() {
        RESPONSE_BODY.set(created("REPLAYED"));

        ApiResponse response = upload(pdf("campione-01"), tokens.get(UserRole.PROCUREMENT_MANAGER));

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(response.json().get("offerId").asString()).isEqualTo(OFFER_ID.toString());
    }

    @Test
    void validationProblemsAreRelayedAs422WithEveryField() {
        RESPONSE_BODY.set("""
                {"outcome":"REJECTED","status":422,"problemCode":"intake_validation_failed",
                 "problemDetail":"Dati di intake non validi: 2 problemi rilevati",
                 "problems":[{"field":"validUntil","message":"La validità è obbligatoria"},
                             {"field":"lines[2].sku","message":"SKU inesistente"}]}
                """);

        ApiResponse response = upload(pdf("campione-04"), tokens.get(UserRole.BUYER));

        assertThat(response.status()).as(response.body()).isEqualTo(422);
        assertThat(response.isProblemJson()).isTrue();
        assertThat(response.code()).isEqualTo("intake_validation_failed");
        JsonNode errors = response.json().get("errors");
        assertThat(errors.size()).isEqualTo(2);
        assertThat(errors.get(0).get("field").asString()).isEqualTo("validUntil");
        assertThat(errors.get(1).get("field").asString()).isEqualTo("lines[2].sku");
        assertThat(errors.get(1).get("message").asString()).isEqualTo("SKU inesistente");
    }

    @Test
    void modelIssuesExplainTheFieldsInPlaceOfTheGenericMessage() {
        RESPONSE_BODY.set("""
                {"outcome":"REJECTED","status":422,"problemCode":"intake_validation_failed",
                 "problemDetail":"Dati di intake non validi: 3 problemi rilevati",
                 "problems":[
                   {"field":"supplierVatNumber","message":"Campo obbligatorio mancante o non determinato dall'estrazione"},
                   {"field":"validUntil","message":"Campo obbligatorio mancante o non determinato dall'estrazione"},
                   {"field":"lines","message":"Almeno una riga è obbligatoria"}],
                 "modelIssues":[
                   {"field":"supplierVatNumber","kind":"MISSING","detail":"Il documento non riporta la partita IVA del fornitore."},
                   {"field":"validUntil","kind":"AMBIGUOUS","detail":"Il documento riporta due date di validità."},
                   {"field":"note","kind":"MISSING","detail":"Nessuna nota presente."}]}
                """);

        ApiResponse response = upload(pdf("fattura"), tokens.get(UserRole.BUYER));

        assertThat(response.status()).as(response.body()).isEqualTo(422);
        JsonNode errors = response.json().get("errors");
        assertThat(errors.size()).isEqualTo(3);
        assertThat(errors.get(0).get("field").asString()).isEqualTo("supplierVatNumber");
        assertThat(errors.get(0).get("message").asString())
                .isEqualTo("Il documento non riporta la partita IVA del fornitore.");
        assertThat(errors.get(1).get("field").asString()).isEqualTo("validUntil");
        assertThat(errors.get(1).get("message").asString())
                .isEqualTo("Il documento riporta due date di validità.");
        // Il motivo c'è solo per i campi che il backend segnala: `lines` resta il generico e
        // `note` (facoltativo) non aggiunge un problema.
        assertThat(errors.get(2).get("field").asString()).isEqualTo("lines");
        assertThat(errors.get(2).get("message").asString()).isEqualTo("Almeno una riga è obbligatoria");
    }

    @Test
    void modelBodyIssueIsSurfacedAlongsideFieldProblems() {
        RESPONSE_BODY.set("""
                {"outcome":"REJECTED","status":422,"problemCode":"intake_validation_failed",
                 "problemDetail":"Dati di intake non validi: 1 problema rilevato",
                 "problems":[{"field":"supplierVatNumber","message":"Campo obbligatorio mancante o non determinato dall'estrazione"}],
                 "modelIssues":[{"field":"body","kind":"INVALID_FORMAT","detail":"La risposta del modello non e' un oggetto JSON valido."}]}
                """);

        ApiResponse response = upload(pdf("risposta-non-json"), tokens.get(UserRole.BUYER));

        assertThat(response.status()).as(response.body()).isEqualTo(422);
        assertThat(response.code()).isEqualTo("intake_validation_failed");
        JsonNode errors = response.json().get("errors");
        assertThat(errors.size()).isEqualTo(2);
        assertThat(errors.get(0).get("field").asString()).isEqualTo("supplierVatNumber");
        assertThat(errors.get(1).get("field").asString()).isEqualTo("body");
        assertThat(errors.get(1).get("message").asString())
                .isEqualTo("La risposta del modello non e' un oggetto JSON valido.");
    }

    @Test
    void idempotencyReuseIsRelayedAs409AndRejectedDocumentAs422() {
        RESPONSE_BODY.set("""
                {"outcome":"REJECTED","status":409,"problemCode":"idempotency_key_reused",
                 "problemDetail":"Chiave di idempotenza già usata con un corpo diverso","problems":[]}
                """);
        ApiResponse reused = upload(pdf("campione-01"), tokens.get(UserRole.BUYER));
        assertThat(reused.status()).isEqualTo(409);
        assertThat(reused.code()).isEqualTo("idempotency_key_reused");

        RESPONSE_BODY.set("""
                {"outcome":"REJECTED","status":0,"problemCode":"document_not_accepted",
                 "problemDetail":"Questo PDF non è fra i cinque documenti di esempio",
                 "problems":[{"field":"document","message":"Questo PDF non è fra i cinque documenti di esempio"}]}
                """);
        ApiResponse rejected = upload(pdf("sconosciuto"), tokens.get(UserRole.BUYER));
        assertThat(rejected.status()).isEqualTo(422);
        assertThat(rejected.code()).isEqualTo("intake_document_not_accepted");
        assertThat(detailOf(rejected)).contains("cinque documenti");
        assertThat(rejected.json().get("errors").get(0).get("field").asString())
                .isEqualTo("document");
    }

    @Test
    void invalidFilesAreRejectedWithoutCallingN8n() {
        RESPONSE_BODY.set(created("CREATED"));

        ApiResponse notPdf = upload("non sono un pdf".getBytes(StandardCharsets.US_ASCII),
                tokens.get(UserRole.BUYER));
        assertThat(notPdf.status()).isEqualTo(400);
        assertThat(notPdf.code()).isEqualTo("validation_failed");
        assertThat(notPdf.json().get("errors").get(0).get("field").asString()).isEqualTo("file");
        assertThat(LAST_REQUEST.get()).isNull();

        ApiResponse empty = upload(new byte[0], tokens.get(UserRole.BUYER));
        assertThat(empty.status()).isEqualTo(400);
        assertThat(empty.code()).isEqualTo("validation_failed");
        assertThat(LAST_REQUEST.get()).isNull();

        ApiResponse missing = post("/api/v1/intake/bridge/offers", "{}", tokens.get(UserRole.BUYER));
        assertThat(missing.status()).as(missing.body()).isEqualTo(400);
        assertThat(missing.code()).isEqualTo("validation_failed");
        assertThat(LAST_REQUEST.get()).isNull();
    }

    @Test
    void oversizedFilesBecome413WithAStableCode() {
        // Oltre 1 MB: lo rifiuta il service con il codice payload_too_large.
        byte[] big = new byte[1024 * 1024 + 1];
        byte[] header = pdf("grande");
        System.arraycopy(header, 0, big, 0, header.length);
        ApiResponse overLimit = upload(big, tokens.get(UserRole.BUYER));
        assertThat(overLimit.status()).as(overLimit.body()).isEqualTo(413);
        assertThat(overLimit.isProblemJson()).isTrue();
        assertThat(overLimit.code()).isEqualTo("payload_too_large");
        assertThat(LAST_REQUEST.get()).isNull();

        // Oltre il limite multipart di Spring (2 MB): MaxUploadSizeExceededException diventa
        // comunque un ProblemDetail 413, mai un 500 internal_error.
        byte[] huge = new byte[2 * 1024 * 1024 + 512];
        System.arraycopy(header, 0, huge, 0, header.length);
        ApiResponse overMultipart = upload(huge, tokens.get(UserRole.BUYER));
        assertThat(overMultipart.status()).as(overMultipart.body()).isEqualTo(413);
        assertThat(overMultipart.code()).isEqualTo("payload_too_large");
        assertThat(LAST_REQUEST.get()).isNull();
    }

    @Test
    void unreachableOrConfusedN8nBecomes503() {
        RESPONSE_BODY.set("non è json");
        ApiResponse unreadable = upload(pdf("x"), tokens.get(UserRole.BUYER));
        assertThat(unreadable.status()).isEqualTo(503);
        assertThat(unreadable.code()).isEqualTo("intake_bridge_unavailable");

        // Il server chiude la connessione senza rispondere: n8n irraggiungibile.
        RESPONSE_BODY.set(null);
        ApiResponse closed = upload(pdf("chiuso"), tokens.get(UserRole.BUYER));
        assertThat(closed.status()).isEqualTo(503);
        assertThat(closed.code()).isEqualTo("intake_bridge_unavailable");
    }

    @Test
    void viewerAndAdminCannotUseTheBridge() {
        RESPONSE_BODY.set(created("CREATED"));

        ApiResponse viewer = upload(pdf("x"), tokens.get(UserRole.VIEWER));
        assertThat(viewer.status()).isEqualTo(403);
        assertThat(viewer.code()).isEqualTo("access_denied");

        ApiResponse admin = upload(pdf("x"), tokens.get(UserRole.ADMIN));
        assertThat(admin.status()).isEqualTo(403);
        assertThat(admin.code()).isEqualTo("access_denied");
        assertThat(LAST_REQUEST.get()).isNull();
    }

    private static HttpServer startWebhook() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext(WEBHOOK_PATH, exchange -> {
                byte[] body = exchange.getRequestBody().readAllBytes();
                LAST_REQUEST.set(new Captured(exchange.getRequestMethod(),
                        exchange.getRequestURI().getPath(),
                        exchange.getRequestHeaders().getFirst("Content-Type"),
                        new String(body, StandardCharsets.ISO_8859_1)));
                String response = RESPONSE_BODY.get();
                if (response == null) {
                    // Simula un n8n che chiude la connessione senza rispondere.
                    exchange.close();
                    return;
                }
                byte[] payload = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, payload.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(payload);
                }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException("Server webhook di prova non avviato", exception);
        }
    }

    private ApiResponse upload(byte[] content, String bearerToken) {
        return uploadFile("/api/v1/intake/bridge/offers", "file", "documento.pdf", content,
                bearerToken);
    }

    private static byte[] pdf(String marker) {
        return ("%PDF-1.4\n% " + marker + "\n").getBytes(StandardCharsets.US_ASCII);
    }

    private static String created(String outcome) {
        return """
                {"outcome":"%s","status":%s,"origin":"webhook","offerId":"%s","offerStatus":"DRAFT",
                 "source":"INTAKE","rfqNumber":"RFQ-2026-000002","supplierVatNumber":"IT11111111111",
                 "lineCount":4,"problemCode":null,"problemDetail":null,"problems":[]}
                """.formatted(outcome, "CREATED".equals(outcome) ? "201" : "200", OFFER_ID);
    }

    private record Captured(String method, String path, String contentType, String body) {
    }
}
