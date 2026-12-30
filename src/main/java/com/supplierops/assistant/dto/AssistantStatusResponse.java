package com.supplierops.assistant.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Stato dell'assistente: un booleano, nessun indirizzo e nessuna chiave.
 *
 * <p>Serve all'interfaccia per decidere se mostrare il pannello attivo o spento con la spiegazione.
 * Come per il ponte di intake, lo stato lo legge qualunque utente autenticato e la risposta non
 * contiene nulla della configurazione del server.</p>
 *
 * @param enabled true se su questo server sono configurati indirizzo e modello del provider
 */
@Schema(description = "Stato dell'assistente in sola lettura")
public record AssistantStatusResponse(
        @Schema(description = "true se l'assistente può rispondere su questo server", example = "false")
        boolean enabled) {
}
