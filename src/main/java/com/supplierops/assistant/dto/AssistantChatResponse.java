package com.supplierops.assistant.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Risposta dell'assistente: testo, documenti citati e quanti strumenti sono stati usati.
 *
 * <p>{@code citations} contiene solo record che gli strumenti hanno davvero letto in questo turno;
 * {@code toolCallsUsed} dice quante letture sono state fatte, quindi quanti passaggi ha richiesto la
 * domanda. Non c'è alcun campo di esito di scrittura: l'assistente non scrive.</p>
 *
 * @param answer testo della risposta, in italiano
 * @param citations documenti su cui la risposta si basa, con la rotta per aprirli
 * @param toolCallsUsed numero di chiamate agli strumenti eseguite in questo turno
 */
@Schema(description = "Risposta dell'assistente in sola lettura")
public record AssistantChatResponse(
        @Schema(description = "Testo della risposta") String answer,
        @Schema(description = "Documenti citati, già verificati dal server")
        List<AssistantCitationResponse> citations,
        @Schema(description = "Chiamate agli strumenti eseguite nel turno", example = "2")
        int toolCallsUsed) {
}
