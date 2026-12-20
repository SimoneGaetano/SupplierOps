package com.supplierops.search.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Risposta della ricerca globale: cinque sezioni, sempre tutte presenti.
 *
 * <p>Le sezioni non richieste con {@code types} arrivano vuote (lista vuota, totale zero), così la
 * forma della risposta non cambia mai e il client non deve distinguere fra "sezione assente" e
 * "nessun risultato". {@code query} riporta il termine effettivamente cercato, dopo il trim.</p>
 *
 * @param query termine cercato, ripulito dagli spazi esterni
 * @param suppliers fornitori per nome e partita IVA (anagrafica condivisa)
 * @param products prodotti per SKU e nome (catalogo condiviso)
 * @param rfqs richieste di offerta per numero e titolo, nell'ambito dell'utente
 * @param orders ordini per numero e nome del fornitore, nell'ambito dell'utente
 * @param incidents incidenti per descrizione e nota di risoluzione, nell'ambito dell'ordine
 */
@Schema(description = "Risultati della ricerca globale, raggruppati per sezione")
public record SearchResponse(
        @Schema(description = "Termine cercato dopo il trim", example = "ronchi") String query,
        @Schema(description = "Fornitori per nome e partita IVA") SearchSectionResponse suppliers,
        @Schema(description = "Prodotti per SKU e nome") SearchSectionResponse products,
        @Schema(description = "Richieste di offerta per numero e titolo") SearchSectionResponse rfqs,
        @Schema(description = "Ordini per numero e nome del fornitore") SearchSectionResponse orders,
        @Schema(description = "Incidenti per descrizione e nota di risoluzione")
        SearchSectionResponse incidents) {
}
