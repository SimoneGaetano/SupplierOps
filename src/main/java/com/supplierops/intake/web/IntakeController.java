package com.supplierops.intake.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.intake.dto.IntakeOfferResponse;
import com.supplierops.intake.dto.IntakeOfferResult;
import com.supplierops.intake.service.IntakeOfferService;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import tools.jackson.databind.JsonNode;

/**
 * Endpoint di intake: crea una bozza di offerta dai dati estratti da un documento commerciale.
 *
 * <p>Il controller è sottile: non conosce la chiave API (la verifica il filtro), non valida i campi
 * (lo fa il parser con il service, per poter elencare tutti i problemi) e non conosce le regole
 * delle offerte. Il corpo arriva come albero JSON perché il contratto di intake ammette solo sei
 * campi e qualunque altro nome deve diventare una voce di {@code errors[]}: un DTO con Bean
 * Validation risponderebbe {@code 400} e si fermerebbe lì.</p>
 *
 * <p>{@code 201} quando l'offerta nasce, {@code 200} quando la stessa chiave ripropone lo stesso
 * contenuto: una ripetizione non è un errore, e chi ha inviato il documento deve poter distinguere
 * «creata ora» da «era già lì». Nessuna conferma: l'offerta è una bozza che il buyer presenterà con
 * l'endpoint normale delle offerte.</p>
 *
 * <p>L'endpoint non usa il token utente: la descrizione OpenAPI non gli attribuisce lo schema
 * {@code bearer}, perché la sua credenziale è l'header {@code X-Intake-Key}.</p>
 */
@RestController
@RequestMapping("/api/v1/intake")
@Tag(name = "Intake", description = "Creazione di una bozza di offerta dai dati estratti da un documento commerciale")
public class IntakeController {

    private final IntakeOfferService intakeService;

    public IntakeController(IntakeOfferService intakeService) {
        this.intakeService = intakeService;
    }

    /**
     * Accetta i dati estratti da un documento e crea la bozza di offerta.
     *
     * @param body corpo secondo il contratto di intake descritto nella documentazione OpenAPI
     * @param idempotencyKey hash SHA-256 del documento: identifica la chiamata ripetuta
     * @return {@code 201} con la bozza creata, {@code 200} se era già stata creata da questa chiave
     */
    @PostMapping("/offers")
    @SecurityRequirements
    ResponseEntity<IntakeOfferResponse> submit(
            @RequestBody JsonNode body,
            @RequestHeader(name = IntakeSecurityFilter.IDEMPOTENCY_HEADER, required = false)
            String idempotencyKey) {
        IntakeOfferResult result = intakeService.submit(body, normalizeIdempotencyKey(idempotencyKey));
        if (result.replayed()) {
            return ResponseEntity.ok(result.response());
        }
        return ResponseEntity.created(offerLocation(result.response().offerId().toString()))
                .body(result.response());
    }

    /**
     * La chiave di idempotenza viaggia in un header, non nel corpo: qui viene solo ripulita dagli
     * spazi. Presenza e lunghezza le controlla il filtro; il controllo duplicato serve se un giorno
     * il filtro venisse disattivato, perché senza chiave l'idempotenza non esiste.
     */
    private static String normalizeIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidRequestException(IntakeSecurityFilter.IDEMPOTENCY_HEADER,
                    "Chiave di idempotenza mancante: header " + IntakeSecurityFilter.IDEMPOTENCY_HEADER
                            + " obbligatorio");
        }
        String trimmed = idempotencyKey.trim();
        if (trimmed.length() > IntakeSecurityFilter.MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new InvalidRequestException(IntakeSecurityFilter.IDEMPOTENCY_HEADER,
                    "Chiave di idempotenza troppo lunga: al massimo "
                            + IntakeSecurityFilter.MAX_IDEMPOTENCY_KEY_LENGTH + " caratteri");
        }
        return trimmed;
    }

    /** L'offerta creata è raggiungibile con l'endpoint normale delle offerte. */
    private static java.net.URI offerLocation(String offerId) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/offers/{id}")
                .buildAndExpand(offerId)
                .toUri();
    }
}
