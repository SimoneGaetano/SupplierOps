package com.supplierops.support;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Provider LLM finto: server HTTP in-process che risponde con copioni preparati dal test.
 *
 * <p>È lo stesso schema del finto webhook n8n dei test del ponte: nessuna rete esterna, nessuna
 * attesa, nessun modello vero. Il test scrive in anticipo la sequenza di risposte (testo, richiesta
 * di strumenti, errore, risposta lenta) e legge poi la richiesta arrivata al provider: così si
 * verifica che il server mandi solo ciò che deve mandare — messaggi e schemi degli strumenti, e
 * nessun dato fuori ambito.</p>
 */
public final class FakeLlmServer {

    /** Percorso atteso: l'indirizzo configurato è la base {@code .../v1} del provider. */
    public static final String COMPLETIONS_PATH = "/v1/chat/completions";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpServer server;
    private final Queue<Reply> replies = new ConcurrentLinkedQueue<>();
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private final java.util.concurrent.atomic.AtomicReference<String> lastAuthorization =
            new java.util.concurrent.atomic.AtomicReference<>();

    public FakeLlmServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException exception) {
            throw new IllegalStateException("Provider finto non avviato", exception);
        }
        server.createContext(COMPLETIONS_PATH, exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            requests.add(new String(body, StandardCharsets.UTF_8));
            lastAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            Reply reply = replies.poll();
            if (reply == null) {
                // Nessun copione preparato: è un errore del test, non del codice sotto test.
                reply = new Reply(500, "{\"error\":\"nessuna risposta preparata\"}", 0);
            }
            if (reply.delayMillis() > 0) {
                try {
                    Thread.sleep(reply.delayMillis());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] payload = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(reply.status(), payload.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(payload);
            }
        });
        server.start();
    }

    /** Indirizzo base da passare a {@code supplierops.assistant.url}. */
    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    public void stop() {
        server.stop(0);
    }

    public void reset() {
        replies.clear();
        requests.clear();
        lastAuthorization.set(null);
    }

    /** Header {@code Authorization} dell'ultima richiesta: serve a verificare la chiave del provider. */
    public String lastAuthorization() {
        return lastAuthorization.get();
    }

    /** Risposta 200 con il corpo JSON indicato. */
    public void enqueue(String bodyJson) {
        replies.add(new Reply(200, bodyJson, 0));
    }

    /** Risposta con uno status HTTP arbitrario (500, 429, ...). */
    public void enqueue(int status, String body) {
        replies.add(new Reply(status, body, 0));
    }

    /** Risposta 200 che arriva dopo un'attesa: serve al caso del timeout. */
    public void enqueueSlow(long delayMillis, String bodyJson) {
        replies.add(new Reply(200, bodyJson, delayMillis));
    }

    /** Quante volte il server ha chiamato il provider in questo test. */
    public int requestCount() {
        return requests.size();
    }

    /** Corpo dell'ultima richiesta arrivata al provider. */
    public JsonNode lastRequest() {
        synchronized (requests) {
            if (requests.isEmpty()) {
                throw new IllegalStateException("Il provider finto non ha ricevuto richieste");
            }
            return JSON.readTree(requests.get(requests.size() - 1));
        }
    }

    // --- Copioni di risposta, già nel formato Chat Completions ---

    /** Risposta del modello con il solo testo. */
    public static String answer(String content) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "assistant");
        message.put("content", content);
        return envelope(message);
    }

    /** Passo di lettura: il modello chiede uno strumento. */
    public record Step(String id, String name, Map<String, Object> arguments) {
    }

    /** Risposta del modello con una sola richiesta di strumento. */
    public static String toolCall(String id, String name, Map<String, Object> arguments) {
        return toolCalls(List.of(new Step(id, name, arguments)));
    }

    /** Risposta del modello con più richieste di strumento nello stesso turno. */
    public static String toolCalls(List<Step> steps) {
        List<Map<String, Object>> calls = new ArrayList<>();
        for (Step step : steps) {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", step.name());
            function.put("arguments", JSON.writeValueAsString(step.arguments()));
            Map<String, Object> call = new LinkedHashMap<>();
            call.put("id", step.id());
            call.put("type", "function");
            call.put("function", function);
            calls.add(call);
        }
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "assistant");
        message.put("tool_calls", calls);
        return envelope(message);
    }

    /** Nomi degli strumenti che il server ha mandato al modello nell'ultima richiesta. */
    public List<String> toolNamesSent() {
        List<String> names = new ArrayList<>();
        JsonNode tools = lastRequest().get("tools");
        if (tools == null || !tools.isArray()) {
            return names;
        }
        for (JsonNode tool : tools) {
            names.add(tool.get("function").get("name").asString());
        }
        return names;
    }

    private static String envelope(Map<String, Object> message) {
        Map<String, Object> choice = new LinkedHashMap<>();
        choice.put("index", 0);
        choice.put("message", message);
        choice.put("finish_reason", "stop");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", "chatcmpl-finto");
        body.put("object", "chat.completion");
        body.put("choices", List.of(choice));
        return JSON.writeValueAsString(body);
    }

    private record Reply(int status, String body, long delayMillis) {
    }
}
