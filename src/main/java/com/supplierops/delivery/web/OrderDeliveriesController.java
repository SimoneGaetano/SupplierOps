package com.supplierops.delivery.web;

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
import com.supplierops.delivery.dto.CreateDeliveryRequest;
import com.supplierops.delivery.dto.DeliveryDetailResponse;
import com.supplierops.delivery.dto.DeliverySummaryResponse;
import com.supplierops.delivery.service.DeliveryService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Consegne viste dall'ordine: registrazione ed elenco.
 *
 * <p>Le rotte partono dall'ordine perché è l'ordine a stabilire cosa si può consegnare: le righe
 * citate nel payload devono essere le sue, e l'ambito dell'attore si applica all'ordine. La
 * {@code Location} della creazione punta alla consegna appena registrata, che ha una rotta propria
 * per il dettaglio.</p>
 *
 * <p>L'elenco non è paginato: le consegne di un ordine sono poche per costruzione (la merce arriva
 * in un numero limitato di volte) e la risposta riporta già data, numero di righe e quantità
 * totale.</p>
 */
@RestController
@RequestMapping("/api/v1/orders/{orderId}/deliveries")
@Tag(name = "Consegne", description = "Registrazione e lettura delle consegne di un ordine approvato")
public class OrderDeliveriesController {

    private final DeliveryService deliveryService;

    public OrderDeliveriesController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @PostMapping
    ResponseEntity<DeliveryDetailResponse> create(@PathVariable UUID orderId,
                                                  @Valid @RequestBody CreateDeliveryRequest request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        DeliveryDetailResponse created =
                deliveryService.create(orderId, request, CurrentActor.from(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/deliveries/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    List<DeliverySummaryResponse> list(@PathVariable UUID orderId,
                                       @AuthenticationPrincipal Jwt jwt) {
        return deliveryService.list(orderId, CurrentActor.from(jwt));
    }
}
