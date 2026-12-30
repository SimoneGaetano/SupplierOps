package com.supplierops.assistant.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Domanda all'assistente, con un breve stralcio dei turni precedenti.
 *
 * <p>Il corpo contiene <strong>solo</strong> testo: nessun identificativo utente, nessun ruolo,
 * nessun filtro. Identità e ruoli si ricavano dal token dell'utente
 * ({@code CurrentActor.from(jwt)}): un campo in più nel corpo viene ignorato e non cambia nulla di
 * ciò che l'assistente può leggere.</p>
 *
 * @param message domanda dell'utente, obbligatoria, al massimo 1000 caratteri
 * @param history ultimi turni della sessione (facoltativa, al massimo 6: tre scambi)
 */
@Schema(description = "Domanda all'assistente in sola lettura")
public record AssistantChatRequest(
        @Schema(description = "Domanda dell'utente (max 1000 caratteri)", example = "Che ordini sono in attesa di approvazione?")
        @NotBlank(message = "La domanda è obbligatoria")
        @Size(max = 1000, message = "La domanda non può superare 1000 caratteri")
        String message,
        @Schema(description = "Turni precedenti della sessione (max 6)")
        @Size(max = 6, message = "La cronologia non può superare 6 turni")
        List<AssistantChatTurn> history) {
}
