package com.supplierops.search.web;

import java.util.List;

import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.common.security.CurrentActor;
import com.supplierops.search.dto.SearchResponse;
import com.supplierops.search.service.SearchService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Ricerca globale, in sola lettura.
 *
 * <p>Una sola rotta {@code GET /api/v1/search}: il controller è sottile e delega al service
 * validazione, ambito e composizione delle sezioni. La lettura è consentita a tutti i ruoli
 * autenticati, come le liste che sostituisce in una barra di ricerca unica; non esiste un
 * permesso proprio della ricerca.</p>
 */
@RestController
@RequestMapping("/api/v1/search")
@Tag(name = "Ricerca globale", description = "Ricerca unica su fornitori, prodotti, RFQ, ordini e incidenti, raggruppata in cinque sezioni")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    /**
     * Cerca il termine in tutte le sezioni richieste.
     *
     * <p>{@code q} è obbligatoria: il parametro mancante produce già un 400 nel formato degli
     * altri errori; vuoto, di soli spazi o oltre 100 lo rifiuta il service con lo stesso formato
     * (una lettera sola è un termine valido). {@code types} accetta i cinque nomi separati da
     * virgola (o ripetuti).</p>
     */
    @GetMapping
    @Operation(
            summary = "Ricerca globale a sezioni",
            description = """
                    Cerca il testo in fornitori (nome, P.IVA), prodotti (SKU, nome), RFQ (numero,
                    titolo), ordini (numero, nome del fornitore) e incidenti (descrizione, nota di
                    risoluzione). Ogni sezione restituisce al massimo 5 voci e il conteggio completo
                    di ciò che l'utente può leggere; l'ordine mette prima chi inizia con il termine,
                    poi chi lo contiene, poi per etichetta o numero. % _ ! sono trattati come testo
                    letterale. Utenti e offerte non sono inclusi.""",
            parameters = {
                    @Parameter(name = "q", required = true,
                            description = "Testo cercato, 1–100 caratteri dopo il trim; % _ ! sono letterali",
                            example = "ronchi"),
                    @Parameter(name = "types",
                            description = "Sezioni da cercare separate da virgola: suppliers, products, rfqs, orders, incidents. Assente o vuoto = tutte",
                            example = "suppliers,rfqs")
            },
            responses = {
                    @ApiResponse(responseCode = "200", description = "Risultati raggruppati nelle cinque sezioni",
                            content = @Content(mediaType = "application/json",
                                    schema = @Schema(implementation = SearchResponse.class),
                                    examples = @ExampleObject(name = "ricerca", value = EXAMPLE))),
                    @ApiResponse(responseCode = "400",
                            description = "q mancante, vuota, di soli spazi o più lunga di 100 caratteri, oppure types con un nome sconosciuto",
                            content = @Content(mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            })
    SearchResponse search(@RequestParam String q,
                          @RequestParam(required = false) List<String> types,
                          @AuthenticationPrincipal Jwt jwt) {
        return searchService.search(q, types, CurrentActor.from(jwt));
    }

    /** Esempio di risposta mostrato in Swagger UI: cinque sezioni, due fornitori e una richiesta. */
    private static final String EXAMPLE = """
            {
              "query": "ronchi",
              "suppliers": {
                "items": [
                  {"id": "11111111-1111-4111-8111-111111111111", "kind": "SUPPLIER", "label": "Ronchi Forniture Srl", "detail": "IT11111111111", "status": "ACTIVE"},
                  {"id": "22222222-2222-4222-8222-222222222222", "kind": "SUPPLIER", "label": "Beta Ronchi Srl", "detail": "IT22222222222", "status": "INACTIVE"}
                ],
                "total": 2
              },
              "products": {"items": [], "total": 0},
              "rfqs": {
                "items": [
                  {"id": "33333333-3333-4333-8333-333333333333", "kind": "RFQ", "label": "RFQ-2026-000001", "detail": "Forniture Ronchi", "status": "SENT"}
                ],
                "total": 1
              },
              "orders": {"items": [], "total": 0},
              "incidents": {"items": [], "total": 0}
            }
            """;
}
