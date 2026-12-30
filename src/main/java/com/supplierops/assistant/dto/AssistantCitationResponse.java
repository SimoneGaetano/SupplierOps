package com.supplierops.assistant.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Un documento citato dalla risposta: il record vero e la rotta dell'interfaccia che lo apre.
 *
 * <p>L'elenco è costruito <strong>dal server</strong> sui soli record restituiti dagli strumenti
 * durante quel turno: il modello non può aggiungere identificativi né inventare collegamenti. La
 * rotta è quella della SPA ({@code /orders/:id}, {@code /reports/:supplierId}, …), quindi il
 * pannello la apre senza ricaricare l'applicazione.</p>
 *
 * @param id identificativo del record
 * @param type tipo del documento: {@code ORDER}, {@code RFQ}, {@code OFFER}, {@code SUPPLIER},
 *     {@code PRODUCT}, {@code DELIVERY}, {@code INCIDENT}, {@code REPORT}
 * @param label etichetta leggibile del record (numero del documento o nome)
 * @param href rotta dell'interfaccia che apre il dettaglio del record
 */
@Schema(description = "Documento citato dalla risposta dell'assistente")
public record AssistantCitationResponse(
        @Schema(description = "Identificativo del record") UUID id,
        @Schema(description = "Tipo del documento", example = "ORDER") String type,
        @Schema(description = "Etichetta leggibile", example = "PO-2026-000001") String label,
        @Schema(description = "Rotta dell'interfaccia", example = "/orders/2f1c…") String href) {
}
