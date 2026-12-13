package com.supplierops.offer.web;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.common.security.CurrentActor;
import com.supplierops.offer.dto.OfferDetailResponse;
import com.supplierops.offer.dto.ReplaceOfferLinesRequest;
import com.supplierops.offer.dto.UpdateOfferRequest;
import com.supplierops.offer.service.OfferService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Offerte viste dalla propria risorsa: dettaglio, composizione della bozza, presentazione e ritiro.
 *
 * <p>Il controller è sottile: valida il formato dell'input, ricava l'attore dal token e delega al
 * service. Lo stato non è mai un campo scrivibile dal client: i cambiamenti passano dalle
 * sotto-risorse di azione {@code /submit} e {@code /withdraw}, così ogni transizione ha un nome e
 * un controllo.</p>
 *
 * <p>Non esiste un {@code DELETE}: un'offerta si ritira e resta leggibile, come ogni documento con
 * uno storico. La registrazione di un'offerta per conto di un fornitore parte invece dalla
 * richiesta di offerta, perché è lì che si conoscono i destinatari.</p>
 */
@RestController
@RequestMapping("/api/v1/offers")
@Tag(name = "Offerte", description = "Dettaglio, righe, presentazione e ritiro di un'offerta")
public class OfferController {

    private final OfferService offerService;

    public OfferController(OfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping("/{id}")
    OfferDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return offerService.get(id, CurrentActor.from(jwt));
    }

    /** Nota e validità della bozza: la registrazione di un'offerta si completa in due passaggi. */
    @PutMapping("/{id}")
    OfferDetailResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateOfferRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return offerService.update(id, request, CurrentActor.from(jwt));
    }

    @PutMapping("/{id}/lines")
    OfferDetailResponse replaceLines(@PathVariable UUID id,
                                     @Valid @RequestBody ReplaceOfferLinesRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return offerService.replaceLines(id, request, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/submit")
    OfferDetailResponse submit(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return offerService.submit(id, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/withdraw")
    OfferDetailResponse withdraw(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return offerService.withdraw(id, CurrentActor.from(jwt));
    }
}
