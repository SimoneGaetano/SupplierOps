package com.supplierops.search.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Una voce della ricerca globale, uguale per tutte le sezioni.
 *
 * <p>Non riusa i DTO delle liste: una barra di ricerca mostra poche informazioni per riga e non
 * deve esporre importi, righe o altri campi che non le servono. Le cinque proprietà bastano a
 * disegnare una voce e a portare il client sul dettaglio del documento con {@code id}.</p>
 *
 * @param id identificativo del documento, da usare per aprire il dettaglio
 * @param kind tipo del documento, coerente con la sezione che lo contiene
 * @param label testo principale: nome del fornitore o del prodotto, numero del documento,
 *     descrizione dell'incidente
 * @param detail testo secondario: P.IVA, SKU, titolo della richiesta, nome del fornitore
 *     dell'ordine, nota di risoluzione dell'incidente (assente se ancora aperto)
 * @param status stato leggibile del documento (per le anagrafiche {@code ACTIVE} o
 *     {@code INACTIVE})
 */
@Schema(description = "Voce di risultato della ricerca globale")
public record SearchItemResponse(
        @Schema(description = "Identificativo del documento") UUID id,
        @Schema(description = "Tipo del documento", example = "SUPPLIER") SearchKind kind,
        @Schema(description = "Testo principale", example = "Ronchi Forniture Srl") String label,
        @Schema(description = "Testo secondario", example = "IT11111111111") String detail,
        @Schema(description = "Stato del documento", example = "ACTIVE") String status) {
}
