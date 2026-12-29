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
 * Guardia della forma del workflow n8n: tre ingressi, un solo flusso a valle.
 *
 * <p>Il ramo pubblico del form, il ramo manuale e il ramo Webhook del ponte devono convergere in
 * <strong>un solo</strong> nodo di validazione dello schema, <strong>un solo</strong>
 * normalizzatore e <strong>una sola</strong> chiamata all'endpoint di intake. Il ramo Webhook non
 * ha allowlist né replay: ogni PDF con testo arriva al modello; il form pubblico resta il percorso
 * dimostrativo con i cinque campioni registrati (in {@code n8n/replay/}) e non deve raggiungere
 * alcun nodo che chiama un modello. L'esportazione non deve contenere credenziali né estrazioni
 * registrate.</p>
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
                "Provider OpenAI?",
                "Modello cloud (OpenAI compatibile)",
                "Prepara la richiesta al modello",
                "Leggi la risposta del modello",
                "Leggi PDF dal disco",
                "Avvio manuale",
                "Webhook: prepara richiesta al modello",
                "Webhook: modello cloud",
                "Webhook: modello cloud (OpenAI compatibile)",
                "Webhook: modello locale (Ollama)",
                "Webhook: leggi la risposta del modello",
                "Webhook: PDF da base64",
                "Webhook: estrai testo dal PDF",
                "Webhook: testo estraibile?",
                "Webhook: testo non estraibile");
    }

    @Test
    void theManualBranchStillReachesTheSameSharedNodes() {
        Set<String> manualNodes = reachableFrom("Avvio manuale");
        assertThat(manualNodes).contains(
                "Modello cloud",
                "Modello locale (Ollama)",
                "Provider OpenAI?",
                "Modello cloud (OpenAI compatibile)",
                "Valida lo schema dell'estrazione",
                "Normalizza al contratto di intake",
                "Invia a SupplierOps",
                "Esito dell'intake");
        // Anche l'avvio manuale conosce i tre provider: ollama, openai (API OpenAI compatibile,
        // per esempio Groq o Gemini) e cloud (Anthropic Messages di default).
        JsonNode manualProvider = workflow.get("connections").get("Quale provider?").get("main");
        assertThat(manualProvider.get(0).get(0).get("node").asString())
                .isEqualTo("Modello locale (Ollama)");
        assertThat(manualProvider.get(1).get(0).get("node").asString()).isEqualTo("Provider OpenAI?");
        JsonNode manualOpenAi = workflow.get("connections").get("Provider OpenAI?").get("main");
        assertThat(manualOpenAi.get(0).get(0).get("node").asString())
                .isEqualTo("Modello cloud (OpenAI compatibile)");
        assertThat(manualOpenAi.get(1).get(0).get("node").asString()).isEqualTo("Modello cloud");
        assertThat(workflow.get("connections").get("Modello cloud (OpenAI compatibile)").get("main")
                .get(0).get(0).get("node").asString()).isEqualTo("Leggi la risposta del modello");
        String manualOpenAiAuth = node("Modello cloud (OpenAI compatibile)").get("parameters")
                .get("headerParameters").get("parameters").get(0).get("value").asString();
        assertThat(manualOpenAiAuth).contains("$env.EXTRACTION_CLOUD_API_KEY");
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

    @Test
    void theWorkflowHasAWebhookEntryThatAnswersWithJson() {
        assertThat(nodesOfType("n8n-nodes-base.webhook")).hasSize(1);
        JsonNode webhook = node("Webhook");
        assertThat(webhook).isNotNull();
        assertThat(webhook.get("parameters").get("httpMethod").asString()).isEqualTo("POST");
        assertThat(webhook.get("parameters").get("path").asString())
                .isEqualTo("intake-offerta-webhook");
        // `lastNode`: il webhook risponde con l'output dell'ultimo nodo del proprio ramo, in JSON.
        // Non si usa il nodo «Respond to Webhook» perché il Form Trigger di n8n rifiuta qualunque
        // workflow in cui quel nodo sia raggiungibile dal form («not supported in workflows
        // initiated by the n8n Form Trigger», verificato dal vivo su n8n 2.17.7).
        assertThat(webhook.get("parameters").get("responseMode").asString())
                .isEqualTo("lastNode");
        assertThat(webhook.get("webhookId").asString()).isNotBlank();
        assertThat(nodesOfType("n8n-nodes-base.respondToWebhook")).isEmpty();

        JsonNode finalResponse = node("Webhook: prepara risposta");
        assertThat(finalResponse).isNotNull();
        assertThat(finalResponse.get("parameters").get("jsCode").asString())
                .contains("origin: 'webhook'").contains("problemCode");
    }

    @Test
    void theWebhookBranchConvergesOnTheSharedValidationAndEndpointNodes() {
        Set<String> webhookNodes = reachableFrom("Webhook");
        assertThat(webhookNodes).contains(
                "Valida lo schema dell'estrazione",
                "Normalizza al contratto di intake",
                "Invia a SupplierOps",
                "Esito dell'intake",
                "Esito dal form?",
                "Esito dal webhook?",
                "Webhook: prepara risposta",
                "Webhook: documento non accettato");
        // Il ramo del ponte usa il proprio ramo modello (senza allowlist) e non deve mai passare
        // dai nodi del percorso manuale né dal replay del form pubblico.
        assertThat(webhookNodes).doesNotContain(
                "Modello cloud",
                "Modello locale (Ollama)",
                "Provider OpenAI?",
                "Modello cloud (OpenAI compatibile)",
                "Prepara la richiesta al modello",
                "Leggi la risposta del modello",
                "Leggi PDF dal disco",
                "Avvio manuale",
                "Leggi replay",
                "Replay come testo",
                "Riconosci documento",
                "Documento riconosciuto?");
        assertThat(webhookNodes).contains(
                "Webhook: PDF da base64",
                "Webhook: estrai testo dal PDF",
                "Webhook: testo estraibile?",
                "Webhook: prepara richiesta al modello",
                "Webhook: modello locale (Ollama)",
                "Webhook: modello cloud",
                "Webhook: modello cloud (OpenAI compatibile)",
                "Webhook: leggi la risposta del modello");
        // I nodi propri del ponte (prima della convergenza) non sono raggiungibili dal form.
        assertThat(reachableFrom("Form pubblico")).doesNotContain(
                "Webhook",
                "Webhook: documento e impronta",
                "Webhook: documento non accettato",
                "Webhook: PDF da base64",
                "Webhook: prepara richiesta al modello",
                "Webhook: modello cloud",
                "Webhook: modello cloud (OpenAI compatibile)",
                "Webhook: modello locale (Ollama)",
                "Webhook: leggi la risposta del modello");
    }

    @Test
    void theWebhookBranchHasNoAllowlistAndAlwaysUsesTheModel() {
        // Nessun nodo di riconoscimento o replay nel ramo Webhook: l'elenco dei campioni resta
        // solo nel form pubblico dimostrativo.
        for (String removed : List.of(
                "Webhook: leggi replay",
                "Webhook: replay come testo",
                "Webhook: riconosci documento",
                "Webhook: documento riconosciuto?",
                "Webhook: usa modello?")) {
            assertThat(node(removed)).as("nodo ancora presente: %s", removed).isNull();
        }

        // Ogni PDF valido arriva direttamente all'estrazione del testo e poi al modello.
        JsonNode printOut = workflow.get("connections").get("Webhook: documento e impronta").get("main");
        assertThat(printOut.get(0).get(0).get("node").asString()).isEqualTo("Webhook: documento valido?");
        JsonNode validOut = workflow.get("connections").get("Webhook: documento valido?").get("main");
        assertThat(validOut.get(0).get(0).get("node").asString()).isEqualTo("Webhook: PDF da base64");
        assertThat(validOut.get(1).get(0).get("node").asString())
                .isEqualTo("Webhook: documento non accettato");
        assertThat(node("Webhook: documento e impronta").get("parameters").get("jsCode").asString())
                .contains("pdfBase64");

        // Senza EXTRACTION_MODEL il ramo non ha un percorso di riserva: lo dice subito.
        String requestCode = node("Webhook: prepara richiesta al modello").get("parameters").get("jsCode").asString();
        assertThat(requestCode)
                .contains("EXTRACTION_MODEL non configurata")
                .contains("non e' un'offerta")
                .contains("UNSUPPORTED");
        // La risposta del ponte porta al backend anche i motivi dichiarati dal modello.
        assertThat(node("Webhook: prepara risposta").get("parameters").get("jsCode").asString())
                .contains("modelIssues");

        // Prompt, schema e documento partono solo dopo l'estrazione riuscita del testo: un PDF
        // illeggibile non deve raggiungere il merge né far esplodere il workflow.
        JsonNode docTextOut = workflow.get("connections").get("Webhook: documento e testo").get("main");
        List<String> docTargets = new ArrayList<>();
        docTextOut.get(0).forEach((target) -> docTargets.add(
                target.get("node").asString() + ":" + target.get("index").asInt()));
        assertThat(docTargets).containsExactly(
                "Webhook: leggi prompt:0",
                "Webhook: leggi schema:0",
                "Webhook: raccogli prompt, schema e documento:2");

        // Il ramo modello del ponte resta autonomo e converge sullo stesso validatore.
        JsonNode readerOut = workflow.get("connections").get("Webhook: leggi la risposta del modello").get("main");
        assertThat(readerOut.get(0).get(0).get("node").asString())
                .isEqualTo("Valida lo schema dell'estrazione");
        JsonNode providerOut = workflow.get("connections").get("Webhook: quale provider?").get("main");
        assertThat(providerOut.get(0).get(0).get("node").asString())
                .isEqualTo("Webhook: modello locale (Ollama)");
        assertThat(providerOut.get(1).get(0).get("node").asString())
                .isEqualTo("Webhook: provider OpenAI?");
        JsonNode openAiOut = workflow.get("connections").get("Webhook: provider OpenAI?").get("main");
        assertThat(openAiOut.get(0).get(0).get("node").asString())
                .isEqualTo("Webhook: modello cloud (OpenAI compatibile)");
        assertThat(openAiOut.get(1).get(0).get("node").asString())
                .isEqualTo("Webhook: modello cloud");

        // Il modello non è un canale verso l'endpoint di intake: l'unica chiamata resta quella condivisa.
        for (String name : List.of(
                "Webhook: modello locale (Ollama)",
                "Webhook: modello cloud",
                "Webhook: modello cloud (OpenAI compatibile)")) {
            String url = node(name).get("parameters").get("url").asString();
            assertThat(url).doesNotContain("/api/v1/intake/offers");
        }
        String openAiAuth = node("Webhook: modello cloud (OpenAI compatibile)").get("parameters")
                .get("headerParameters").get("parameters").get(0).get("value").asString();
        assertThat(openAiAuth).contains("$env.EXTRACTION_CLOUD_API_KEY");

        // Il lettore del modello ripulisce la risposta e degrada in issues[] invece di
        // far fallire il workflow: il validatore condiviso non deve lanciare errori.
        String readerCode = node("Webhook: leggi la risposta del modello").get("parameters").get("jsCode").asString();
        assertThat(readerCode)
                .contains("$('Webhook: prepara richiesta al modello')")
                .contains("origin: 'webhook'")
                .contains("fallback")
                .contains("issues")
                .contains("rawModelOutput");
        // Un PDF illeggibile o senza testo non deve far fallire il workflow: l'estrazione
        // devia sul rifiuto leggibile (document_not_accepted) prima di chiamare il modello.
        assertThat(node("Webhook: estrai testo dal PDF").get("onError").asString())
                .isEqualTo("continueErrorOutput");
        JsonNode extractOut = workflow.get("connections").get("Webhook: estrai testo dal PDF").get("main");
        assertThat(extractOut.get(0).get(0).get("node").asString()).isEqualTo("Webhook: testo estraibile?");
        assertThat(extractOut.get(1).get(0).get("node").asString()).isEqualTo("Webhook: testo non estraibile");
        JsonNode textOut = workflow.get("connections").get("Webhook: testo estraibile?").get("main");
        assertThat(textOut.get(0).get(0).get("node").asString()).isEqualTo("Webhook: documento e testo");
        assertThat(textOut.get(1).get(0).get("node").asString()).isEqualTo("Webhook: testo non estraibile");
        assertThat(workflow.get("connections").get("Webhook: testo non estraibile").get("main")
                .get(0).get(0).get("node").asString()).isEqualTo("Webhook: documento non accettato");
    }

    @Test
    void theOriginDecidesBetweenTheFormPageAndTheWebhookJson() {
        JsonNode formGuard = node("Esito dal form?").get("parameters").get("conditions")
                .get("conditions").get(0).get("leftValue");
        assertThat(formGuard.asString()).contains("origin === 'form'");
        JsonNode webhookGuard = node("Esito dal webhook?").get("parameters").get("conditions")
                .get("conditions").get(0).get("leftValue");
        assertThat(webhookGuard.asString()).contains("origin === 'webhook'");
        // Ogni ramo conserva la propria origine: il form 'form', il ponte 'webhook'.
        assertThat(node("Webhook: documento e impronta").get("parameters").get("jsCode").asString())
                .contains("origin: 'webhook'");
        assertThat(node("Webhook: documento non accettato").get("parameters").get("jsCode").asString())
                .contains("origin: 'webhook'");
        assertThat(node("Riconosci documento").get("parameters").get("jsCode").asString())
                .contains("origin: 'form'");
        // L'esito del form ha due uscite: la pagina finale e il controllo per il webhook.
        JsonNode formOut = workflow.get("connections").get("Esito dal form?").get("main");
        assertThat(formOut.size()).isEqualTo(2);
        assertThat(formOut.get(1).get(0).get("node").asString()).isEqualTo("Esito dal webhook?");
        JsonNode webhookOut = workflow.get("connections").get("Esito dal webhook?").get("main");
        assertThat(webhookOut.get(0).get(0).get("node").asString())
                .isEqualTo("Webhook: prepara risposta");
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
