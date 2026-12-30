package com.supplierops.assistant.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.common.security.CurrentActor;

/**
 * Citazioni verificate: unit test senza contesto Spring.
 *
 * <p>È la difesa contro il difetto più probabile di un modello piccolo: inventare o storpiare un
 * identificativo. Le citazioni si costruiscono solo sui record letti; un identificativo che il
 * modello scrive ma nessuno strumento ha restituito viene sostituito con un segnaposto.</p>
 */
class AssistantToolContextTest {

    private static final CurrentActor ACTOR = new CurrentActor(UUID.randomUUID(), Set.of("BUYER"));

    private static final UUID ORDER_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID SUPPLIER_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID INVENTED_ID = UUID.fromString("33333333-3333-4333-8333-333333333333");

    @Test
    void citationsAreOnlyTheDocumentsNamedInTheAnswerWhenThereAreAny() {
        AssistantToolContext context = new AssistantToolContext(ACTOR);
        context.cite(ORDER_ID, "ORDER", "PO-2026-000001", "/orders/" + ORDER_ID);
        context.cite(SUPPLIER_ID, "SUPPLIER", "Alfa Srl", "/suppliers/" + SUPPLIER_ID);

        List<AssistantCitation> citations = context.citationsFor(
                "L'ordine PO-2026-000001 (" + ORDER_ID + ") è in attesa di approvazione.");

        assertThat(citations).extracting(AssistantCitation::id).containsExactly(ORDER_ID);
        assertThat(citations.get(0).href()).isEqualTo("/orders/" + ORDER_ID);
    }

    @Test
    void withoutNamedIdentifiersTheContextCitesTheFirstDocumentsRead() {
        AssistantToolContext context = new AssistantToolContext(ACTOR);
        context.cite(ORDER_ID, "ORDER", "PO-2026-000001", "/orders/" + ORDER_ID);
        context.cite(SUPPLIER_ID, "SUPPLIER", "Alfa Srl", "/suppliers/" + SUPPLIER_ID);

        List<AssistantCitation> citations = context.citationsFor("Ci sono due ordini aperti.");

        assertThat(citations).extracting(AssistantCitation::id).containsExactly(ORDER_ID, SUPPLIER_ID);
    }

    @Test
    void anInventedIdentifierNeverBecomesACitationAndIsNeutralisedInTheText() {
        AssistantToolContext context = new AssistantToolContext(ACTOR);
        context.cite(ORDER_ID, "ORDER", "PO-2026-000001", "/orders/" + ORDER_ID);

        String answer = "L'ordine " + ORDER_ID + " e anche " + INVENTED_ID + " sono in bozza.";
        String sanitized = context.sanitize(answer);

        assertThat(sanitized).contains(ORDER_ID.toString());
        assertThat(sanitized).doesNotContain(INVENTED_ID.toString());
        assertThat(sanitized).contains("[riferimento non disponibile]");
        assertThat(context.citationsFor(sanitized)).extracting(AssistantCitation::id)
                .containsExactly(ORDER_ID);
        assertThat(context.knows(INVENTED_ID)).isFalse();
    }

    @Test
    void theSameDocumentKeepsTheFirstLabelItWasCitedWith() {
        AssistantToolContext context = new AssistantToolContext(ACTOR);
        context.cite(SUPPLIER_ID, "SUPPLIER", "Alfa Srl", "/suppliers/" + SUPPLIER_ID);
        context.cite(SUPPLIER_ID, "SUPPLIER", "Alfa Srl (seconda lettura)", "/suppliers/" + SUPPLIER_ID);

        assertThat(context.citationsFor("")).extracting(AssistantCitation::label)
                .containsExactly("Alfa Srl");
    }

    @Test
    void aTextWithoutDocumentsIsLeftAsItIs() {
        AssistantToolContext context = new AssistantToolContext(ACTOR);

        assertThat(context.sanitize("Risposta senza documenti.")).isEqualTo("Risposta senza documenti.");
        assertThat(context.citationsFor("Risposta senza documenti.")).isEmpty();
    }

    @Test
    void everyDocumentTypeOpensTheRightSpaRoute() {
        assertThat(AssistantTools.route("ORDER", ORDER_ID)).isEqualTo("/orders/" + ORDER_ID);
        assertThat(AssistantTools.route("RFQ", ORDER_ID)).isEqualTo("/rfqs/" + ORDER_ID);
        assertThat(AssistantTools.route("OFFER", ORDER_ID)).isEqualTo("/offers/" + ORDER_ID);
        assertThat(AssistantTools.route("SUPPLIER", ORDER_ID)).isEqualTo("/suppliers/" + ORDER_ID);
        assertThat(AssistantTools.route("PRODUCT", ORDER_ID)).isEqualTo("/products/" + ORDER_ID);
        assertThat(AssistantTools.route("DELIVERY", ORDER_ID)).isEqualTo("/deliveries/" + ORDER_ID);
        assertThat(AssistantTools.route("INCIDENT", ORDER_ID)).isEqualTo("/incidents/" + ORDER_ID);
        assertThat(AssistantTools.route("REPORT", ORDER_ID)).isEqualTo("/reports/" + ORDER_ID);
    }
}
