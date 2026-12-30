package com.supplierops.assistant.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Un turno precedente della conversazione, per dare un minimo di contesto alla domanda nuova.
 *
 * <p>La conversazione vive solo in memoria nel browser: il client rimanda gli ultimi scambi, il
 * server li valida e li rimette in testa al messaggio prima della domanda. {@code role} accetta
 * solo {@code user} e {@code assistant}: un ruolo diverso (per esempio {@code system}) è un errore
 * di richiesta, perché permetterebbe al client di riscrivere le istruzioni del server.</p>
 *
 * @param role {@code user} oppure {@code assistant}
 * @param content testo del turno, 1–2000 caratteri dopo il trim
 */
@Schema(description = "Turno precedente della conversazione")
public record AssistantChatTurn(
        @Schema(description = "Chi ha parlato: user o assistant", example = "user") String role,
        @Schema(description = "Testo del turno", example = "Quali ordini sono in attesa di approvazione?")
        String content) {
}
