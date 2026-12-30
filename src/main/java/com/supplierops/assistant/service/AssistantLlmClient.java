package com.supplierops.assistant.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.supplierops.common.error.AssistantUnavailableException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Client HTTP del provider del modello: protocollo Chat Completions OpenAI-compatibile.
 *
 * <p>Una sola chiamata, nessuna libreria: il corpo è il JSON standard ({@code model},
 * {@code messages}, {@code tools}, {@code tool_choice}), l'autenticazione è l'header
 * {@code Authorization: Bearer} quando c'è una chiave. Lo stesso protocollo vale per Groq, Gemini,
 * OpenAI e per un Ollama locale: cambia solo l'indirizzo configurato.</p>
 *
 * <p>Il parsing è <strong>difensivo</strong>: i modelli piccoli rispondono con formati un po'
 * diversi (testo vuoto, argomenti degli strumenti come oggetto invece che come stringa, blocchi
 * {@code <think>} dei modelli di ragionamento). Niente di tutto questo deve diventare un errore
 * interno: si ripulisce ciò che si capisce e, se la risposta non è utilizzabile, si risponde
 * {@code 503 assistant_unavailable}. Chiave e indirizzo non finiscono mai nei log né nel messaggio
 * d'errore: si logga solo il tipo di guasto e, se c'è, lo status HTTP.</p>
 */
@Component
public class AssistantLlmClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(AssistantLlmClient.class);

    /** Attesa massima per aprire la connessione verso il provider. */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private final AssistantProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;

    public AssistantLlmClient(AssistantProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) CONNECT_TIMEOUT.toMillis());
        requestFactory.setReadTimeout(
                (int) Math.min(Integer.MAX_VALUE, properties.timeout().toMillis()));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /** Un turno del modello: testo della risposta e strumenti che chiede di eseguire. */
    public record Turn(String content, List<ToolCall> toolCalls) {

        public Turn {
            toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        }

        /** True se il modello vuole leggere qualcosa prima di rispondere. */
        public boolean wantsTools() {
            return !toolCalls.isEmpty();
        }
    }

    /**
     * Richiesta di esecuzione di uno strumento.
     *
     * @param id identificativo della chiamata, da rimandare nel messaggio {@code tool}
     * @param name nome dello strumento
     * @param arguments argomenti come testo JSON (stringa vuota se assenti)
     */
    public record ToolCall(String id, String name, String arguments) {
    }

    /**
     * Invia la conversazione al provider e legge la risposta.
     *
     * @param messages messaggi in ordine: sistema, cronologia, domanda, turni con strumenti
     * @param tools schemi degli strumenti
     * @return testo e strumenti richiesti
     * @throws AssistantUnavailableException se il provider non risponde, risponde male o risponde
     *     in un formato non leggibile
     */
    public Turn complete(List<Map<String, Object>> messages, JsonNode tools) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.modelOrNull());
        body.put("messages", messages);
        body.put("temperature", 0);
        body.put("stream", false);
        if (tools != null && tools.size() > 0) {
            body.put("tools", tools);
            body.put("tool_choice", "auto");
        }
        String raw;
        try {
            raw = restClient.post()
                    .uri(properties.completionsEndpoint())
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        String apiKey = properties.apiKeyOrNull();
                        if (apiKey != null) {
                            headers.setBearerAuth(apiKey);
                        }
                    })
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException exception) {
            // 429 del provider, 500, 401 per una chiave sbagliata: per l'utente è lo stesso caso,
            // il modello non è disponibile adesso. Lo status resta nei log, il corpo no.
            LOGGER.warn("Assistente: il provider ha risposto {}", exception.getStatusCode().value());
            throw new AssistantUnavailableException(
                    "Il servizio del modello ha rifiutato la richiesta: riprovare più tardi");
        } catch (RestClientException exception) {
            LOGGER.warn("Assistente: provider non raggiungibile ({})",
                    exception.getClass().getSimpleName());
            throw new AssistantUnavailableException(
                    "Il servizio del modello non è raggiungibile: riprovare più tardi");
        }
        return parse(raw);
    }

    /** Legge la risposta del provider: primo elemento di {@code choices}, con difese sul formato. */
    private Turn parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AssistantUnavailableException(
                    "Il modello ha restituito una risposta vuota: riprovare più tardi");
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(raw);
        } catch (JacksonException exception) {
            LOGGER.warn("Assistente: risposta del provider non leggibile come JSON");
            throw new AssistantUnavailableException(
                    "Il modello ha restituito una risposta non leggibile: riprovare più tardi");
        }
        if (root == null || !root.isObject()) {
            throw new AssistantUnavailableException(
                    "Il modello ha restituito una risposta non leggibile: riprovare più tardi");
        }
        JsonNode choices = root.get("choices");
        if (choices == null || !choices.isArray() || choices.size() == 0) {
            throw new AssistantUnavailableException(
                    "Il modello ha restituito una risposta senza scelte: riprovare più tardi");
        }
        JsonNode message = choices.get(0).get("message");
        if (message == null || !message.isObject()) {
            throw new AssistantUnavailableException(
                    "Il modello ha restituito una risposta senza messaggio: riprovare più tardi");
        }
        return normalise(cleanText(text(message.get("content"))), toolCalls(message.get("tool_calls")));
    }

    /**
     * Riordina un turno in cui il modello ha scritto la chiamata a uno strumento <strong>come
     * testo</strong> invece di usare il campo {@code tool_calls}.
     *
     * <p>Succede con alcuni modelli piccoli o addestrati al codice: il contenuto della risposta è un
     * oggetto JSON del tipo {@code {"name":"list_orders","arguments":{…}}}. È un formato sbagliato ma
     * leggibile, e vale la pena eseguirlo: se lo si ignorasse, l'utente vedrebbe un JSON al posto di
     * una risposta. Si accetta solo un oggetto con {@code name} testuale e {@code arguments} (o
     * {@code parameters}) come oggetto; tutto il resto resta testo e viene mostrato così com'è.</p>
     */
    private Turn normalise(String content, List<ToolCall> calls) {
        if (!calls.isEmpty() || content == null || !content.startsWith("{")) {
            return new Turn(content, calls);
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(content);
        } catch (JacksonException exception) {
            return new Turn(content, calls);
        }
        if (root == null || !root.isObject()) {
            return new Turn(content, calls);
        }
        JsonNode name = root.get("name");
        JsonNode arguments = root.get("arguments") == null ? root.get("parameters") : root.get("arguments");
        if (name == null || name.isNull() || arguments == null || !arguments.isObject()) {
            return new Turn(content, calls);
        }
        String toolName = name.asString();
        if (toolName == null || toolName.isBlank()) {
            return new Turn(content, calls);
        }
        LOGGER.info("Assistente: il modello ha scritto la chiamata allo strumento come testo");
        return new Turn(null, List.of(new ToolCall("call_text_1", toolName.strip(),
                jsonMapper.writeValueAsString(arguments))));
    }

    /** Strumenti richiesti dal modello; una richiesta senza nome viene ignorata. */
    private List<ToolCall> toolCalls(JsonNode node) {
        List<ToolCall> calls = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return calls;
        }
        for (JsonNode call : node) {
            JsonNode function = call.get("function");
            String name = function == null ? null : text(function.get("name"));
            if (name == null) {
                continue;
            }
            String id = text(call.get("id"));
            if (id == null) {
                id = "call_" + (calls.size() + 1);
            }
            calls.add(new ToolCall(id, name.strip(), arguments(function.get("arguments"))));
        }
        return calls;
    }

    /**
     * Argomenti dello strumento come testo: il protocollo li vuole in una stringa JSON, ma qualche
     * provider li manda già come oggetto. In quel caso si riscrivono in stringa.
     */
    private String arguments(JsonNode node) {
        if (node == null || node.isNull()) {
            return "{}";
        }
        if (node.isObject() || node.isArray()) {
            return jsonMapper.writeValueAsString(node);
        }
        String raw = node.asString();
        return raw == null || raw.isBlank() ? "{}" : raw;
    }

    /** Testo di un campo, {@code null} se assente o vuoto. */
    private static String text(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        String value = node.asString();
        return value == null || value.isBlank() ? null : value;
    }

    /**
     * Ripulisce il testo del modello: toglie i blocchi {@code <think>…</think>} che i modelli di
     * ragionamento antepongono alla risposta (anche troncati, senza chiusura) e normalizza gli
     * spazi. Un testo vuoto dopo la pulizia vale come assente.
     */
    private static String cleanText(String content) {
        if (content == null) {
            return null;
        }
        String cleaned = content.replaceAll("(?s)<think>.*?</think>", "");
        int open = cleaned.indexOf("<think>");
        if (open >= 0) {
            cleaned = cleaned.substring(0, open);
        }
        String stripped = cleaned.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
