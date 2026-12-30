package com.supplierops.assistant.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.supplierops.common.security.CurrentActor;

/**
 * Contesto di un turno dell'assistente: l'utente che ha chiesto e i documenti letti finora.
 *
 * <p>Vive una sola richiesta HTTP. Gli strumenti registrano qui ogni record che restituiscono
 * ({@link #cite}); alla fine il contesto produce le citazioni della risposta e ripulisce il testo
 * del modello. È la difesa contro la fantasia più plausibile di un modello piccolo: inventare un
 * identificativo o cambiarlo di un carattere.</p>
 *
 * <ul>
 *   <li>Le citazioni sono solo record letti: il testo del modello non aggiunge nulla;</li>
 *   <li>se la risposta nomina degli identificativi, si citano quei documenti; se non ne nomina
 *       nessuno (succede spesso con i modelli piccoli), si citano i primi documenti letti, così
 *       l'utente vede comunque su cosa si basa la risposta;</li>
 *   <li>un identificativo che compare nel testo ma non è fra i documenti letti viene sostituito con
 *       un segnaposto: non deve poter sembrare un collegamento vero.</li>
 * </ul>
 */
public final class AssistantToolContext {

    /** Citazioni restituite al massimo: una risposta leggibile, non un indice. */
    static final int MAX_CITATIONS = 8;

    /** Citazioni usate quando la risposta non nomina identificativi: i primi documenti letti. */
    static final int FALLBACK_CITATIONS = 5;

    private static final String UNVERIFIED_REFERENCE = "[riferimento non disponibile]";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final CurrentActor actor;
    private final Map<UUID, AssistantCitation> cited = new LinkedHashMap<>();

    public AssistantToolContext(CurrentActor actor) {
        this.actor = actor;
    }

    /** Utente autenticato: è l'identità con cui ogni strumento legge dai service. */
    public CurrentActor actor() {
        return actor;
    }

    /**
     * Registra un documento letto. La prima registrazione vince: lo stesso record può comparire in
     * più strumenti (un ordine e il suo fornitore) e l'etichetta non deve cambiare fra due letture.
     */
    public void cite(UUID id, String type, String label, String href) {
        if (id == null || type == null || href == null) {
            return;
        }
        cited.putIfAbsent(id, new AssistantCitation(id, type, label == null ? type : label, href));
    }

    /** True se l'identificativo corrisponde a un documento letto in questo turno. */
    public boolean knows(UUID id) {
        return cited.containsKey(id);
    }

    /**
     * Citazioni da restituire per questa risposta: i documenti nominati nel testo o, se il testo
     * non ne nomina nessuno, i primi documenti letti.
     */
    public List<AssistantCitation> citationsFor(String answer) {
        String text = answer == null ? "" : answer.toLowerCase(Locale.ROOT);
        List<AssistantCitation> mentioned = new ArrayList<>();
        for (AssistantCitation citation : cited.values()) {
            if (text.contains(citation.id().toString())) {
                mentioned.add(citation);
            }
        }
        List<AssistantCitation> source = mentioned.isEmpty() ? List.copyOf(cited.values()) : mentioned;
        return List.copyOf(source.subList(0, Math.min(source.size(), MAX_CITATIONS)));
    }

    /**
     * Sostituisce con un segnaposto ogni identificativo che compare nel testo senza corrispondere a
     * un documento letto: il modello può sbagliare, ma la risposta non deve contenere un
     * collegamento che non esiste.
     */
    public String sanitize(String answer) {
        if (answer == null) {
            return null;
        }
        Matcher matcher = UUID_PATTERN.matcher(answer);
        StringBuilder cleaned = new StringBuilder();
        while (matcher.find()) {
            String candidate = matcher.group();
            boolean known = parse(candidate).map(cited::containsKey).orElse(false);
            matcher.appendReplacement(cleaned,
                    Matcher.quoteReplacement(known ? candidate : UNVERIFIED_REFERENCE));
        }
        matcher.appendTail(cleaned);
        return cleaned.toString();
    }

    private static Optional<UUID> parse(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
