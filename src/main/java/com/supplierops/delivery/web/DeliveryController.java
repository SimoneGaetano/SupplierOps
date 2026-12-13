package com.supplierops.delivery.web;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.common.security.CurrentActor;
import com.supplierops.delivery.dto.DeliveryDetailResponse;
import com.supplierops.delivery.service.DeliveryService;

import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Consegne viste dalla propria risorsa: solo lettura.
 *
 * <p>Non esiste un {@code POST} qui (si registra dalla rotta dell'ordine, dove si conoscono le righe
 * consegnabili) e non esiste un {@code DELETE}: una consegna registrata è un fatto, e un errore si
 * documenta con un incidente. Il dettaglio porta le righe con prodotto, quantità e nota.</p>
 */
@RestController
@RequestMapping("/api/v1/deliveries")
@Tag(name = "Consegne", description = "Dettaglio di una consegna registrata")
public class DeliveryController {

    private final DeliveryService deliveryService;

    public DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @GetMapping("/{id}")
    DeliveryDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return deliveryService.get(id, CurrentActor.from(jwt));
    }
}
