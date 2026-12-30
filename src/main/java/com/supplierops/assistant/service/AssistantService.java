package com.supplierops.assistant.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

import com.supplierops.assistant.dto.AssistantChatRequest;
import com.supplierops.assistant.dto.AssistantChatResponse;
import com.supplierops.assistant.dto.AssistantChatTurn;
import com.supplierops.assistant.dto.AssistantCitationResponse;
import com.supplierops.common.error.AssistantNotConfiguredException;
import com.supplierops.common.error.AssistantUnavailableException;
import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.time.BusinessClock;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Assistente in sola lettura: orchestra il turno di conversazione.
 *
 * <p>Il turno è un ciclo breve e chiuso: si manda al modello il messaggio di sistema (istruzioni e
 * digest), la cronologia, la domanda e gli schemi degli strumenti; se il modello chiede di leggere
 * qualcosa, si esegue la lettura con l'identità dell'utente e si rimanda il risultato; quando
 * risponde con del testo, il turno finisce. Il ciclo ha un tetto rigido di passaggi
 * ({@code supplierops.assistant.max-steps}, default 4): un modello piccolo può richiamare lo stesso
 * strumento all'infinito e la risposta non deve dipendere dalla sua pazienza. Raggiunto il tetto,
 * l'assistente lo dichiara invece di continuare a leggere.</p>
 *
 * <p>Le citazioni non vengono dal testo del modello: si costruiscono sui soli record restituiti
 * dagli strumenti in questo turno ({@link AssistantToolContext}). Nessuna conversazione viene
 * salvata: la cronologia arriva dal client, viene validata e usata solo qui.</p>
 */
@Service
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantService {

    /** Lunghezza massima della domanda, in caratteri dopo il trim. */
    static final int MAX_MESSAGE_LENGTH = 1000;

    /** Lunghezza massima del testo di un turno di cronologia. */
    static final int MAX_TURN_LENGTH = 2000;

    /** Turni di cronologia accettati: tre scambi, quanto basta per una domanda di seguito. */
    static final int MAX_HISTORY_TURNS = 6;

    /** Risposta quando il modello continua a chiedere strumenti oltre il tetto di passaggi. */
    static final String LIMIT_ANSWER = "Ho raggiunto il limite di %d passaggi di lettura per questa"
            + " domanda. Prova a restringerla: per esempio indica un numero di ordine, di richiesta"
            + " di offerta o il nome di un fornitore.";

    private final AssistantProperties properties;
    private final AssistantTools tools;
    private final AssistantLlmClient llmClient;
    private final AssistantPromptBuilder promptBuilder;
    private final BusinessClock businessClock;
    private final JsonMapper jsonMapper;

    public AssistantService(AssistantProperties properties, AssistantTools tools,
                            AssistantLlmClient llmClient, AssistantPromptBuilder promptBuilder,
                            BusinessClock businessClock, JsonMapper jsonMapper) {
        this.properties = properties;
        this.tools = tools;
        this.llmClient = llmClient;
        this.promptBuilder = promptBuilder;
        this.businessClock = businessClock;
        this.jsonMapper = jsonMapper;
    }

    /** True se indirizzo e modello sono configurati: l'assistente può rispondere. */
    public boolean isEnabled() {
        return properties.isConfigured();
    }

    /**
     * Esegue un turno: valida la domanda, chiama il modello, esegue gli strumenti che chiede e
     * restituisce testo e citazioni verificate.
     *
     * @param request domanda e breve cronologia
     * @param actor utente autenticato: identità usata da ogni lettura
     * @return risposta con citazioni solo sui record davvero letti
     */
    public AssistantChatResponse chat(AssistantChatRequest request, CurrentActor actor) {
        if (!isEnabled()) {
            throw new AssistantNotConfiguredException();
        }
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(message("system", promptBuilder.systemPrompt(actor, businessClock)));
        messages.addAll(history(request.history()));
        messages.add(message("user", question(request.message())));

        AssistantToolContext context = new AssistantToolContext(actor);
        JsonNode schema = tools.schema();
        int toolCalls = 0;
        int maxSteps = properties.maxSteps();
        for (int step = 1; step <= maxSteps; step++) {
            AssistantLlmClient.Turn turn = llmClient.complete(messages, schema);
            if (!turn.wantsTools()) {
                return respond(turn.content(), context, toolCalls);
            }
            messages.add(assistantTurn(turn));
            for (AssistantLlmClient.ToolCall call : turn.toolCalls()) {
                String result = tools.execute(call.name(), arguments(call), context);
                messages.add(toolMessage(call.id(), result));
                toolCalls++;
            }
        }
        return respond(LIMIT_ANSWER.formatted(maxSteps), context, toolCalls);
    }

    /** Chiude il turno: ripulisce il testo, sceglie le citazioni verificate e compone la risposta. */
    private AssistantChatResponse respond(String content, AssistantToolContext context,
                                          int toolCalls) {
        if (content == null || content.isBlank()) {
            throw new AssistantUnavailableException(
                    "Il modello non ha restituito testo: riprovare più tardi");
        }
        String answer = context.sanitize(content);
        List<AssistantCitationResponse> citations = context.citationsFor(answer).stream()
                .map(citation -> new AssistantCitationResponse(citation.id(), citation.type(),
                        citation.label(), citation.href()))
                .toList();
        return new AssistantChatResponse(answer, citations, toolCalls);
    }

    /** Domanda ripulita e validata: obbligatoria, al massimo 1000 caratteri. */
    private static String question(String message) {
        String trimmed = message == null ? "" : message.strip();
        if (trimmed.isEmpty()) {
            throw new InvalidRequestException("message", "La domanda è obbligatoria");
        }
        if (trimmed.length() > MAX_MESSAGE_LENGTH) {
            throw new InvalidRequestException("message",
                    "La domanda non può superare " + MAX_MESSAGE_LENGTH + " caratteri");
        }
        return trimmed;
    }

    /**
     * Cronologia del client: solo turni {@code user} e {@code assistant}, testo non vuoto ed entro
     * il limite. Un ruolo diverso viene rifiutato: permetterebbe di riscrivere le istruzioni.
     */
    private static List<Map<String, Object>> history(List<AssistantChatTurn> turns) {
        List<Map<String, Object>> messages = new ArrayList<>();
        if (turns == null || turns.isEmpty()) {
            return messages;
        }
        if (turns.size() > MAX_HISTORY_TURNS) {
            throw new InvalidRequestException("history",
                    "La cronologia non può superare " + MAX_HISTORY_TURNS + " turni");
        }
        for (AssistantChatTurn turn : turns) {
            String role = role(turn == null ? null : turn.role());
            if (role == null) {
                throw new InvalidRequestException("history[].role",
                        "Ruolo non valido: usare user oppure assistant");
            }
            String content = turn.content() == null ? "" : turn.content().strip();
            if (content.isEmpty()) {
                throw new InvalidRequestException("history[].content",
                        "Il testo di un turno non può essere vuoto");
            }
            if (content.length() > MAX_TURN_LENGTH) {
                throw new InvalidRequestException("history[].content",
                        "Il testo di un turno non può superare " + MAX_TURN_LENGTH + " caratteri");
            }
            messages.add(message(role, content));
        }
        return messages;
    }

    private static String role(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.strip().toLowerCase(Locale.ROOT)) {
            case "user" -> "user";
            case "assistant" -> "assistant";
            default -> null;
        };
    }

    private static Map<String, Object> message(String role, String content) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    /** Turno dell'assistente con le chiamate agli strumenti, come lo vuole il protocollo. */
    private static Map<String, Object> assistantTurn(AssistantLlmClient.Turn turn) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "assistant");
        if (turn.content() != null) {
            message.put("content", turn.content());
        }
        List<Map<String, Object>> calls = new ArrayList<>();
        for (AssistantLlmClient.ToolCall call : turn.toolCalls()) {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", call.name());
            function.put("arguments", call.arguments());
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", call.id());
            entry.put("type", "function");
            entry.put("function", function);
            calls.add(entry);
        }
        message.put("tool_calls", calls);
        return message;
    }

    private static Map<String, Object> toolMessage(String toolCallId, String content) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "tool");
        message.put("tool_call_id", toolCallId);
        message.put("content", content);
        return message;
    }

    /**
     * Argomenti dello strumento come albero JSON. Un testo non leggibile non interrompe il turno: lo
     * strumento risponderà che il parametro manca o non è valido.
     */
    private JsonNode arguments(AssistantLlmClient.ToolCall call) {
        String raw = call.arguments();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return jsonMapper.readTree(raw);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
