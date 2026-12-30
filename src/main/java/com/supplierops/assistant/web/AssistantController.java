package com.supplierops.assistant.web;

import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.assistant.dto.AssistantChatRequest;
import com.supplierops.assistant.dto.AssistantChatResponse;
import com.supplierops.assistant.dto.AssistantStatusResponse;
import com.supplierops.assistant.service.AssistantService;
import com.supplierops.common.security.CurrentActor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Assistente in sola lettura: stato del servizio e domanda.
 *
 * <p>È l'unico ingresso del modulo. Il controller è sottile: legge l'identità dal token, applica il
 * rate limit proprio e delega. Nessun identificativo utente, ruolo o filtro arriva dal corpo della
 * richiesta: l'attore si costruisce dal {@code Jwt} ({@code CurrentActor.from(jwt)}), come in ogni
 * altro controller, quindi l'ambito dei record non è influenzabile dal client.</p>
 *
 * <p>Le due rotte sono per tutti i ruoli autenticati: l'assistente legge con i permessi di chi
 * chiede (un {@code VIEWER} vede quello che vede un {@code VIEWER}). Presso il modulo non esiste
 * alcuna rotta di scrittura.</p>
 */
@RestController
@RequestMapping("/api/v1/assistant")
@Tag(name = "Assistente", description = "Assistente in sola lettura sui dati dell'utente, con citazioni ai documenti")
public class AssistantController {

    private final AssistantService assistantService;
    private final AssistantRateLimiter rateLimiter;

    public AssistantController(AssistantService assistantService, AssistantRateLimiter rateLimiter) {
        this.assistantService = assistantService;
        this.rateLimiter = rateLimiter;
    }

    /** Stato dell'assistente: un booleano, nessun indirizzo e nessuna chiave. */
    @GetMapping("/status")
    @Operation(
            summary = "Stato dell'assistente",
            description = "Dice se indirizzo e modello del provider sono configurati su questo server:"
                    + " con false il pannello resta visibile ma spento e non invia domande")
    AssistantStatusResponse status() {
        return new AssistantStatusResponse(assistantService.isEnabled());
    }

    /**
     * Domanda all'assistente: la risposta cita solo i documenti davvero letti in questo turno.
     *
     * @param request domanda (1–1000 caratteri) e cronologia facoltativa (max 6 turni)
     * @param jwt token dell'utente: identità e ruoli per ogni lettura
     * @param httpRequest richiesta HTTP, serve al rate limit per IP + utente
     * @return testo della risposta, citazioni verificate e numero di chiamate agli strumenti
     */
    @PostMapping("/chat")
    @Operation(
            summary = "Domanda all'assistente in sola lettura",
            description = """
                    Risponde su ordini, richieste di offerta, confronto offerte, incidenti e KPI
                    fornitori visibili all'utente, e spiega le regole di dominio. L'assistente non
                    può creare, modificare, approvare né annullare nulla: gli strumenti sono sole
                    letture, eseguite con i permessi e l'ambito dell'utente. 503
                    assistant_not_configured senza modello configurato, 503 assistant_unavailable se
                    il provider non risponde o risponde male, 429 too_many_attempts oltre il limite
                    di domande.""",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Risposta con citazioni verificate",
                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                    schema = @Schema(implementation = AssistantChatResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Domanda o cronologia non valide (validation_failed)",
                            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(responseCode = "429", description = "Troppe domande (too_many_attempts)",
                            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(responseCode = "503",
                            description = "Assistente spento (assistant_not_configured) o provider non disponibile (assistant_unavailable)",
                            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                    schema = @Schema(implementation = ProblemDetail.class)))
            })
    AssistantChatResponse chat(@Valid @RequestBody AssistantChatRequest request,
                               @AuthenticationPrincipal Jwt jwt,
                               HttpServletRequest httpRequest) {
        CurrentActor actor = CurrentActor.from(jwt);
        rateLimiter.acquire(httpRequest, actor);
        return assistantService.chat(request, actor);
    }
}
