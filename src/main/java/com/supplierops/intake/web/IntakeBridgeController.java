package com.supplierops.intake.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.supplierops.intake.dto.IntakeBridgeOfferResponse;
import com.supplierops.intake.dto.IntakeBridgeStatusResponse;
import com.supplierops.intake.service.IntakeBridgeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Ponte della sezione «Intake da PDF»: stato del ponte e inoltro del PDF al webhook n8n.
 *
 * <p>È l'unica parte dell'intake che usa il token dell'utente: la chiama l'interfaccia web,
 * non la pipeline. La lettura dello stato è aperta a ogni utente autenticato (l'interfaccia
 * deve sapere se mostrare la sezione attiva o oscurata); l'invio richiede i ruoli che possono
 * creare offerte, cioè {@code PROCUREMENT_MANAGER} e {@code BUYER}. Le regole stanno in
 * {@code SecurityConfig}: qui non c'è nulla da decidere, solo da delegare.</p>
 *
 * <p>Il file arriva come multipart nella parte {@code file}; il controller non guarda il
 * contenuto (lo fa il service) e non conosce né l'URL del webhook né la chiave d'intake.</p>
 */
@RestController
@RequestMapping("/api/v1/intake/bridge")
@Tag(name = "Intake", description = "Ponte verso il workflow n8n e creazione di una bozza di offerta dai dati estratti da un documento")
public class IntakeBridgeController {

    private final IntakeBridgeService bridgeService;

    public IntakeBridgeController(IntakeBridgeService bridgeService) {
        this.bridgeService = bridgeService;
    }

    /** Stato del ponte: un booleano, nessun indirizzo interno. */
    @GetMapping
    @Operation(
            summary = "Stato del ponte di intake",
            description = "Dice se il webhook n8n è configurato su questo server: con false la sezione "
                    + "«Intake da PDF» resta visibile ma oscurata e non parte nessun caricamento")
    IntakeBridgeStatusResponse status() {
        return new IntakeBridgeStatusResponse(bridgeService.isEnabled());
    }

    /**
     * Inoltra il documento al webhook n8n e restituisce l'esito strutturato.
     *
     * @param file documento PDF dell'offerta, al massimo 1 MB
     * @return {@code 201} bozza creata, {@code 200} bozza già creata dalla stessa impronta
     */
    @PostMapping("/offers")
    @Operation(
            summary = "Inoltra un PDF al workflow n8n",
            description = """
                    Controlla che il file sia un PDF non vuoto entro 1 MB, lo inoltra al webhook n8n \
                    configurato e restituisce l'esito del workflow: 201 con la bozza creata, 200 se la \
                    stessa impronta aveva già creato una bozza, 422 con l'elenco completo dei problemi \
                    (intake_validation_failed, con il motivo dichiarato dal modello per ogni campo \
                    quando presente) o il rifiuto del documento (intake_document_not_accepted), \
                    409 se la chiave identifica un contenuto diverso (idempotency_key_reused), 503 se il \
                    ponte non è configurato o n8n non è raggiungibile. Il documento non valido viene \
                    rifiutato senza contattare n8n.""",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Bozza di offerta creata",
                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                    schema = @Schema(implementation = IntakeBridgeOfferResponse.class))),
                    @ApiResponse(responseCode = "200", description = "Bozza già creata dalla stessa impronta",
                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                    schema = @Schema(implementation = IntakeBridgeOfferResponse.class))),
                    @ApiResponse(responseCode = "422",
                            description = "Dati non validi (intake_validation_failed) o documento rifiutato (intake_document_not_accepted)",
                            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(responseCode = "503",
                            description = "Ponte non configurato (intake_bridge_not_configured) o n8n non raggiungibile (intake_bridge_unavailable)",
                            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                    schema = @Schema(implementation = ProblemDetail.class)))
            })
    ResponseEntity<IntakeBridgeOfferResponse> submit(
            @Parameter(description = "Documento PDF dell'offerta, al massimo 1 MB")
            @RequestParam(name = "file", required = false) MultipartFile file) {
        IntakeBridgeService.BridgeOutcome outcome = bridgeService.submit(file);
        HttpStatus status = outcome.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(outcome.response());
    }
}
