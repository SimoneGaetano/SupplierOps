package com.supplierops.search.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Una sezione della ricerca globale: le prime voci e il conteggio completo.
 *
 * <p>{@code items} contiene al massimo cinque elementi; {@code total} conta tutti i documenti che
 * l'utente può leggere e corrispondono al termine, non solo quelli restituiti. Una sezione non
 * richiesta con {@code types} resta presente con lista vuota e totale zero.</p>
 *
 * @param items prime voci della sezione, al massimo cinque, in ordine deterministico
 * @param total numero complessivo di documenti visibili che corrispondono al termine
 */
@Schema(description = "Sezione della ricerca globale")
public record SearchSectionResponse(
        @Schema(description = "Prime voci della sezione (al massimo 5)") List<SearchItemResponse> items,
        @Schema(description = "Conteggio completo dei documenti visibili che corrispondono", example = "3")
        long total) {
}
