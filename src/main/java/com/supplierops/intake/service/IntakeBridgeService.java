package com.supplierops.intake.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import com.supplierops.common.error.ApiException;
import com.supplierops.common.error.ApiFieldError;
import com.supplierops.common.error.IdempotencyKeyReusedException;
import com.supplierops.common.error.IntakeBridgeNotConfiguredException;
import com.supplierops.common.error.IntakeBridgeUnavailableException;
import com.supplierops.common.error.IntakeDocumentNotAcceptedException;
import com.supplierops.common.error.IntakeValidationException;
import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.error.PayloadTooLargeException;
import com.supplierops.intake.dto.IntakeBridgeOfferResponse;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ponte fra la sezione locale «Intake da PDF» e il webhook n8n.
 *
 * <p>Spring non estrae nulla dal PDF e non chiama modelli: controlla che il file sia un PDF non
 * vuoto entro 1 MB (firma {@code %PDF-}), lo inoltra come multipart al webhook configurato e
 * traduce la risposta JSON del workflow negli stessi esiti dell'endpoint di intake
 * ({@code 201}/{@code 200}/{@code 422}/{@code 409}). Nel {@code 422} i motivi dichiarati dal
 * modello ({@code modelIssues}) sostituiscono il messaggio generico del campo corrispondente.
 * Webhook non configurato: {@code 503 intake_bridge_not_configured}; n8n irraggiungibile o
 * risposta illeggibile: {@code 503 intake_bridge_unavailable}. L'URL del webhook e la chiave
 * d'intake restano sul server: il browser autentica il ponte con il token dell'utente in
 * memoria.</p>
 */
@Service
public class IntakeBridgeService {

    private static final Logger LOGGER = LoggerFactory.getLogger(IntakeBridgeService.class);

    /** Limite del documento accettato dal ponte e dal workflow: 1 MB. */
    static final int MAX_DOCUMENT_BYTES = 1024 * 1024;

    /** Firma dei file PDF: l'unico controllo sul contenuto che il ponte fa. */
    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    /** Nome della parte multipart attesa dal webhook n8n: lo stesso campo del form pubblico. */
    static final String WEBHOOK_FILE_PART = "documento";

    /** Attesa massima per aprire la connessione verso n8n locale. */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private static final String DEFAULT_FILE_NAME = "documento.pdf";

    private final IntakeProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;

    public IntakeBridgeService(IntakeProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) CONNECT_TIMEOUT.toMillis());
        requestFactory.setReadTimeout(
                (int) Math.min(Integer.MAX_VALUE, properties.bridge().timeout().toMillis()));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /** True se il webhook n8n è configurato: il ponte può inoltrare documenti. */
    public boolean isEnabled() {
        return properties.isBridgeConfigured();
    }

    /** Esito di un invio riuscito: bozza creata ora ({@code 201}) o già creata ({@code 200}). */
    public record BridgeOutcome(boolean created, IntakeBridgeOfferResponse response) {
    }

    /** Inoltra il documento al webhook n8n e traduce la risposta del workflow. */
    public BridgeOutcome submit(MultipartFile file) {
        if (!isEnabled()) {
            throw new IntakeBridgeNotConfiguredException();
        }
        byte[] bytes = validatedPdf(file);
        String fileName = safeFileName(file.getOriginalFilename());
        String webhookResponse = forwardToWebhook(bytes, fileName);
        return interpret(webhookResponse);
    }

    /** Controlli locali sul file: nessuna chiamata di rete se il documento non è utilizzabile. */
    private static byte[] validatedPdf(MultipartFile file) {
        if (file == null) {
            throw new InvalidRequestException("file", "Il documento dell'offerta è obbligatorio");
        }
        if (file.isEmpty()) {
            throw new InvalidRequestException("file", "Il documento caricato è vuoto");
        }
        if (file.getSize() > MAX_DOCUMENT_BYTES) {
            throw new PayloadTooLargeException("Il documento supera il limite di 1 MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new InvalidRequestException("file", "Impossibile leggere il documento caricato");
        }
        if (bytes.length > MAX_DOCUMENT_BYTES) {
            throw new PayloadTooLargeException("Il documento supera il limite di 1 MB");
        }
        if (bytes.length < PDF_SIGNATURE.length
                || !Arrays.equals(Arrays.copyOf(bytes, PDF_SIGNATURE.length), PDF_SIGNATURE)) {
            throw new InvalidRequestException("file",
                    "Il documento non è un PDF: manca la firma %PDF- in apertura");
        }
        return bytes;
    }

    /**
     * Invia il PDF al webhook n8n come multipart, con la stessa parte del form pubblico
     * ({@code documento}). I timeout sono quelli configurati: se n8n non risponde entro
     * l'attesa, l'esito è un 503 leggibile e non una richiesta appesa.
     */
    private String forwardToWebhook(byte[] bytes, String fileName) {
        String webhookUrl = properties.bridge().webhookUrlOrNull();
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add(WEBHOOK_FILE_PART, new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return fileName;
            }
        });
        try {
            return restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(parts)
                    .exchange((request, response) -> {
                        byte[] raw = response.getBody() == null
                                ? new byte[0]
                                : response.getBody().readAllBytes();
                        return new String(raw, StandardCharsets.UTF_8);
                    });
        } catch (RestClientException exception) {
            LOGGER.warn("Ponte di intake: webhook n8n non raggiungibile ({})",
                    exception.getClass().getSimpleName());
            throw new IntakeBridgeUnavailableException(
                    "Il servizio n8n non è raggiungibile: controllare che il workflow locale sia avviato");
        }
    }

    /** Traduce la risposta JSON del webhook negli esiti dell'API. */
    private BridgeOutcome interpret(String webhookResponse) {
        JsonNode root = parseObject(webhookResponse);
        String outcome = text(root, "outcome");
        String problemCode = text(root, "problemCode");
        if (problemCode != null) {
            throw problemFor(problemCode, root);
        }
        if (!"CREATED".equals(outcome) && !"REPLAYED".equals(outcome)) {
            throw new IntakeBridgeUnavailableException(
                    "Il workflow n8n ha restituito un esito non riconosciuto");
        }
        String offerId = text(root, "offerId");
        if (offerId == null) {
            throw new IntakeBridgeUnavailableException(
                    "Il workflow n8n non ha restituito la bozza di offerta");
        }
        IntakeBridgeOfferResponse response;
        try {
            response = new IntakeBridgeOfferResponse(UUID.fromString(offerId),
                    text(root, "offerStatus"), text(root, "source"), text(root, "rfqNumber"),
                    text(root, "supplierVatNumber"), integer(root, "lineCount"));
        } catch (IllegalArgumentException exception) {
            throw new IntakeBridgeUnavailableException(
                    "Il workflow n8n ha restituito un identificativo di offerta non valido");
        }
        return new BridgeOutcome("CREATED".equals(outcome), response);
    }

    private JsonNode parseObject(String body) {
        if (body == null || body.isBlank()) {
            throw new IntakeBridgeUnavailableException(
                    "Il workflow n8n ha restituito una risposta vuota");
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(body);
        } catch (JacksonException exception) {
            throw new IntakeBridgeUnavailableException(
                    "Il workflow n8n ha restituito una risposta non leggibile");
        }
        if (root == null || !root.isObject()) {
            throw new IntakeBridgeUnavailableException(
                    "Il workflow n8n ha restituito una risposta non leggibile");
        }
        return root;
    }

    private static ApiException problemFor(String problemCode, JsonNode root) {
        return switch (problemCode) {
            case "intake_validation_failed" -> new IntakeValidationException(errorsFrom(root));
            case "idempotency_key_reused" -> new IdempotencyKeyReusedException();
            case "document_not_accepted" -> new IntakeDocumentNotAcceptedException(
                    detailOr(root, "Il documento non è stato accettato dal workflow n8n"));
            default -> new IntakeBridgeUnavailableException(
                    "Il workflow n8n ha segnalato un problema non gestito: " + problemCode);
        };
    }

    /**
     * Problemi del {@code 422}: i campi sono quelli elencati dal contratto di intake, ma quando il
     * modello ha dichiarato in {@code modelIssues} il motivo di un campo (per esempio «Il documento
     * è una fattura, non un'offerta»), quel motivo sostituisce il messaggio generico del campo.
     * Le voci del modello su campi che il backend non segnala non vengono aggiunte, salvo il
     * dettaglio su {@code body} (per esempio una risposta non JSON del modello): viene esposto come
     * problema aggiuntivo per non perdere il motivo dichiarato dal lettore.
     */
    private static List<ApiFieldError> errorsFrom(JsonNode root) {
        Map<String, String> modelDetails = modelIssueDetails(root);
        List<ApiFieldError> errors = new ArrayList<>();
        JsonNode problems = root.get("problems");
        if (problems != null && problems.isArray()) {
            for (JsonNode problem : problems) {
                String field = text(problem, "field");
                String message = text(problem, "message");
                if (field != null && message != null) {
                    errors.add(new ApiFieldError(field, modelDetails.getOrDefault(field, message)));
                }
            }
        }
        String bodyDetail = modelDetails.get("body");
        if (bodyDetail != null && errors.stream().noneMatch(error -> "body".equals(error.field()))) {
            errors.add(new ApiFieldError("body", bodyDetail));
        }
        if (errors.isEmpty()) {
            errors.add(new ApiFieldError("body", detailOr(root, "Dati dell'offerta non validi")));
        }
        return errors;
    }

    /** Motivi dichiarati dal modello per campo: il primo dettaglio non vuoto vince. */
    private static Map<String, String> modelIssueDetails(JsonNode root) {
        Map<String, String> details = new LinkedHashMap<>();
        JsonNode issues = root.get("modelIssues");
        if (issues == null || !issues.isArray()) {
            return details;
        }
        for (JsonNode issue : issues) {
            String field = text(issue, "field");
            String detail = text(issue, "detail");
            if (field != null && detail != null) {
                details.putIfAbsent(field, detail);
            }
        }
        return details;
    }

    private static String detailOr(JsonNode root, String fallback) {
        String detail = text(root, "problemDetail");
        return detail == null ? fallback : detail;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asString();
        return text.isBlank() ? null : text;
    }

    private static Integer integer(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isNumber() ? value.asInt() : null;
    }

    /** Nome del file da mandare a n8n: senza percorsi né caratteri di controllo. */
    private static String safeFileName(String original) {
        if (original == null) {
            return DEFAULT_FILE_NAME;
        }
        String cleaned = original.replaceAll("[\\\\/\\p{Cntrl}]", "").trim();
        return cleaned.isEmpty() ? DEFAULT_FILE_NAME : cleaned;
    }
}
