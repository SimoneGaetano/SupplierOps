package com.supplierops.offer.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.supplierops.common.security.CurrentActor;
import com.supplierops.offer.dto.CreateOfferRequest;
import com.supplierops.offer.dto.OfferComparisonResponse;
import com.supplierops.offer.dto.OfferDetailResponse;
import com.supplierops.offer.dto.OfferSummaryResponse;
import com.supplierops.offer.dto.SelectOfferRequest;
import com.supplierops.offer.service.OfferService;
import com.supplierops.rfq.dto.RfqDetailResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Offerte viste dalla richiesta di offerta: registrazione, elenco, confronto e aggiudicazione.
 *
 * <p>Sono le rotte che partono dalla richiesta perché è la richiesta a conoscere i fornitori
 * invitati: registrare un'offerta senza sapere chi è stato invitato non avrebbe senso. La selezione
 * restituisce la richiesta aggiudicata, cioè lo stesso documento che restituiscono le altre azioni
 * sulla richiesta.</p>
 *
 * <p>L'elenco è una lista semplice e non paginata: le offerte di una richiesta sono poche per
 * costruzione, una per fornitore invitato. Il confronto è una lettura derivata, senza stato
 * proprio: non ha senso salvarlo.</p>
 */
@RestController
@RequestMapping("/api/v1/rfqs/{rfqId}")
@Tag(name = "Offerte della richiesta", description = "Registrazione, elenco, confronto neutro e selezione dell'offerta vincente")
public class RfqOffersController {

    private final OfferService offerService;

    public RfqOffersController(OfferService offerService) {
        this.offerService = offerService;
    }

    @PostMapping("/offers")
    ResponseEntity<OfferDetailResponse> create(@PathVariable UUID rfqId,
                                               @Valid @RequestBody CreateOfferRequest request,
                                               @AuthenticationPrincipal Jwt jwt) {
        OfferDetailResponse created = offerService.create(rfqId, request, CurrentActor.from(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/offers/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/offers")
    List<OfferSummaryResponse> list(@PathVariable UUID rfqId, @AuthenticationPrincipal Jwt jwt) {
        return offerService.list(rfqId, CurrentActor.from(jwt));
    }

    @GetMapping("/offers/comparison")
    OfferComparisonResponse comparison(@PathVariable UUID rfqId, @AuthenticationPrincipal Jwt jwt) {
        return offerService.comparison(rfqId, CurrentActor.from(jwt));
    }

    @PostMapping("/selection")
    RfqDetailResponse select(@PathVariable UUID rfqId,
                             @Valid @RequestBody SelectOfferRequest request,
                             @AuthenticationPrincipal Jwt jwt) {
        return offerService.select(rfqId, request.offerId(), CurrentActor.from(jwt));
    }
}
