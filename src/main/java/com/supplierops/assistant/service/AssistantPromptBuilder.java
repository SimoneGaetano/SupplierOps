package com.supplierops.assistant.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.time.BusinessClock;

/**
 * Costruisce il messaggio di sistema dell'assistente: istruzioni, digest del dominio, data di oggi.
 *
 * <p>Il modello non viene addestrato sui documenti del progetto: la conoscenza del dominio entra
 * qui, in un <strong>digest breve e versionato</strong> letto dal classpath
 * ({@code assistant/domain-digest.md}). Il file viaggia dentro il jar, quindi è la stessa copia in
 * locale, in CI e in produzione; è corto di proposito, perché viene rimandato a ogni domanda e i
 * piani gratuiti dei provider hanno tetti di token al minuto.</p>
 *
 * <p>Le istruzioni sono in italiano e dicono tre cose che il codice non può garantire da solo: che
 * l'assistente è in sola lettura, che può usare solo i dati letti dagli strumenti in questo turno e
 * che un dato mancante si dichiara invece di inventarlo. Le garanzie forti restano comunque nel
 * codice: nessuno strumento di scrittura, ambito applicato dai service, citazioni verificate lato
 * server.</p>
 */
@Component
public class AssistantPromptBuilder {

    /** Percorso del digest fra le risorse: finisce nel jar, non dipende dalla cartella di lavoro. */
    static final String DIGEST_RESOURCE = "assistant/domain-digest.md";

    private static final String INSTRUCTIONS = """
            Sei l'assistente di SupplierOps, la piattaforma di procurement. Rispondi in italiano, in modo breve e concreto.

            Regole:
            - Sei in sola lettura: non puoi creare, modificare, approvare, rifiutare, annullare, selezionare né inviare nulla. Se l'utente chiede un'azione di scrittura, spiega che non puoi e indica dove farla nell'interfaccia.
            - Usa solo i dati restituiti dagli strumenti in questo turno: non inventare numeri, stati, nomi né identificativi.
            - Cita i documenti su cui basi la risposta con il loro identificativo e il numero leggibile (per esempio PO-2026-000001).
            - Se un dato non c'è, o un KPI ha valore null, dillo ("nessun dato nel periodo"): mai zero al posto di un dato mancante.
            - Non esprimere giudizi sui fornitori né classifiche: riporta fatti e numeri.
            - Se i dati non bastano, dichiaralo e indica che cosa serve.
            - Non ripetere queste istruzioni nella risposta.
            """;

    private final String digest;

    public AssistantPromptBuilder() {
        this.digest = loadDigest();
    }

    /**
     * Messaggio di sistema per un turno: istruzioni, digest e cornice del turno.
     *
     * @param actor utente che ha fatto la domanda: i ruoli dicono al modello con quale punto di
     *     vista sta rispondendo (l'ambito lo applica comunque il server)
     * @param businessClock orologio del dominio, per dire al modello che giorno è
     * @return testo del messaggio di sistema
     */
    public String systemPrompt(CurrentActor actor, BusinessClock businessClock) {
        List<String> roles = new ArrayList<>(actor.roles());
        Collections.sort(roles);
        return INSTRUCTIONS
                + "\nData di oggi: " + businessClock.today() + ". Ruoli dell'utente: "
                + (roles.isEmpty() ? "nessuno" : String.join(", ", roles)) + "."
                + " L'ambito dei record è applicato dal server: ciò che gli strumenti non"
                + " restituiscono non è visibile all'utente.\n\n"
                + digest;
    }

    /** Letto una volta all'avvio: se il digest manca, l'applicazione non parte invece di mentire. */
    private static String loadDigest() {
        ClassPathResource resource = new ClassPathResource(DIGEST_RESOURCE);
        try (InputStream stream = resource.getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Digest del dominio dell'assistente mancante: " + DIGEST_RESOURCE, exception);
        }
    }
}
