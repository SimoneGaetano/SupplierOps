package com.supplierops.intake;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Guardia della forma del workflow n8n: due ingressi, un solo flusso a valle.
 *
 * <p>Il ramo pubblico del form e il ramo manuale con il modello devono convergere in
 * <strong>un solo</strong> nodo di validazione dello schema, <strong>un solo</strong>
 * normalizzatore e <strong>una sola</strong> chiamata all'endpoint di intake. Il ramo pubblico
 * non deve raggiungere alcun nodo che chiama un modello, e l'esportazione non deve contenere
 * credenziali né estrazioni registrate (che vivono in {@code n8n/replay/}).</p>
 */
class N8nWorkflowStructureTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path WORKFLOW = Path.of("n8n", "workflows", "smart-offer-intake.json");

    private final JsonNode workflow;
    private final String rawText;

    N8nWorkflowStructureTest() throws IOException {
        this.rawText = Files.readString(WORKFLOW, StandardCharsets.UTF_8);
        this.workflow = JSON.readTree(rawText);
    }

    @Test
    void theWorkflowHasAManualTriggerAndAPublicFormTrigger() {
        assertThat(nodesOfType("n8n-nodes-base.manualTrigger")).hasSize(1);
        assertThat(nodesOfType("n8n-nodes-base.formTrigger")).hasSize(1);
        JsonNode form = node("Form pubblico");
        assertThat(form).isNotNull();
        JsonNode fields = form.get("parameters").get("formFields").get("values");
        assertThat(fields.size()).isEqualTo(1);
        JsonNode field = fields.get(0);
        assertThat(field.get("fieldType").asString()).isEqualTo("file");
        assertThat(field.get("fieldName").asString()).isEqualTo("documento");
        assertThat(field.get("multipleFiles").asBoolean()).isFalse();
        assertThat(field.get("acceptFileTypes").asString()).isEqualTo(".pdf");
        assertThat(field.get("requiredField").asBoolean()).isTrue();
        assertThat(form.get("parameters").get("options").get("path").asString())
                .isEqualTo("intake-offerta");
        assertThat(node("Fine del form")).isNotNull();
        assertThat(node("Fine del form").get("parameters").get("operation").asString())
                .isEqualTo("completion");
    }

    @Test
    void thereIsOneValidatorOneNormaliserAndOneEndpointCall() {
        assertThat(countByName("Valida lo schema dell'estrazione")).isEqualTo(1);
        assertThat(countByName("Normalizza al contratto di intake")).isEqualTo(1);
        assertThat(countByName("Invia a SupplierOps")).isEqualTo(1);
        long endpointCalls = 0;
        for (JsonNode node : workflow.get("nodes")) {
            JsonNode parameters = node.get("parameters");
            JsonNode url = parameters == null ? null : parameters.get("url");
            if (url != null && url.isString() && url.asString().contains("/api/v1/intake/offers")) {
                endpointCalls++;
            }
        }
        assertThat(endpointCalls).isEqualTo(1);
    }
    @Test
    void thePublicBranchNeverReachesAModelNode() {
        Set<String> publicNodes = reachableFrom("Form pubblico");
        assertThat(publicNodes).contains(
                "Valida lo schema dell'estrazione",
                "Normalizza al contratto di intake",
                "Invia a SupplierOps",
                "Esito dell'intake",
                "Fine del form");
        assertThat(publicNodes).doesNotContain(
                "Modello cloud",
                "Modello locale (Ollama)",
                "Prepara la richiesta al modello",
                "Leggi la risposta del modello",
                "Leggi PDF dal disco",
                "Avvio manuale");
    }

    @Test
    void theManualBranchStillReachesTheSameSharedNodes() {
        Set<String> manualNodes = reachableFrom("Avvio manuale");
        assertThat(manualNodes).contains(
                "Modello cloud",
                "Modello locale (Ollama)",
                "Valida lo schema dell'estrazione",
                "Normalizza al contratto di intake",
                "Invia a SupplierOps",
                "Esito dell'intake");
        // La pagina finale del form è raggiungibile solo dopo il controllo sull'origine:
        // il percorso manuale si ferma all'esito e non esegue il nodo Form Ending.
        assertThat(manualNodes).contains("Esito dal form?");
        JsonNode guard = node("Esito dal form?").get("parameters").get("conditions")
                .get("conditions").get(0).get("leftValue");
        assertThat(guard.asString()).contains("origin === 'form'");
        assertThat(manualNodes).doesNotContain("Form pubblico");
    }

    @Test
    void theEndpointCallToleratesTheWakeOfTheDemoApplication() {
        JsonNode endpoint = node("Invia a SupplierOps");
        assertThat(endpoint.get("retryOnFail").asBoolean()).isTrue();
        assertThat(endpoint.get("maxTries").asInt()).isGreaterThanOrEqualTo(5);
        assertThat(endpoint.get("waitBetweenTries").asInt()).isGreaterThanOrEqualTo(15000);
        assertThat(endpoint.get("parameters").get("options").get("timeout").asInt())
                .isGreaterThanOrEqualTo(120000);
    }

    @Test
    void theExportContainsNoCredentialsAndNoRecordedExtractions() {
        assertThat(rawText).doesNotContain("\"credentials\"");
        assertThat(rawText).doesNotContain("IT11111111111");
        assertThat(rawText).doesNotContain("DEMO-005");
        assertThat(rawText).contains("$env.SUPPLIEROPS_INTAKE_API_KEY");
    }

    private JsonNode node(String name) {
        for (JsonNode node : workflow.get("nodes")) {
            if (name.equals(node.get("name").asString())) {
                return node;
            }
        }
        return null;
    }

    private int countByName(String name) {
        int count = 0;
        for (JsonNode node : workflow.get("nodes")) {
            if (name.equals(node.get("name").asString())) {
                count++;
            }
        }
        return count;
    }

    private List<JsonNode> nodesOfType(String type) {
        List<JsonNode> result = new ArrayList<>();
        for (JsonNode node : workflow.get("nodes")) {
            if (type.equals(node.get("type").asString())) {
                result.add(node);
            }
        }
        return result;
    }

    private Set<String> reachableFrom(String start) {
        JsonNode connections = workflow.get("connections");
        Set<String> visited = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            if (!visited.add(current)) {
                continue;
            }
            JsonNode outgoing = connections.get(current);
            if (outgoing == null || outgoing.get("main") == null) {
                continue;
            }
            JsonNode outputs = outgoing.get("main");
            for (int output = 0; output < outputs.size(); output++) {
                JsonNode targets = outputs.get(output);
                for (int index = 0; index < targets.size(); index++) {
                    queue.add(targets.get(index).get("node").asString());
                }
            }
        }
        return visited;
    }
}
