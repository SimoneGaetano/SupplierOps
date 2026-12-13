package com.supplierops.incident.web;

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
import com.supplierops.incident.dto.CreateIncidentRequest;
import com.supplierops.incident.dto.IncidentDetailResponse;
import com.supplierops.incident.dto.IncidentSummaryResponse;
import com.supplierops.incident.service.IncidentService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Contestazioni viste dall'ordine: apertura ed elenco.
 *
 * <p>Si apre dalla rotta dell'ordine perché è l'ordine il contesto del problema: le consegne e le
 * righe citate devono essere sue. La {@code Location} punta alla contestazione, che ha una rotta
 * propria per dettaglio e chiusura.</p>
 *
 * <p>L'elenco della sotto-risorsa non è paginato: gli incidenti di un ordine sono pochi e servono
 * tutti insieme per capire cosa è andato storto; la ricerca su più ordini ha invece la rotta
 * paginata {@code /api/v1/incidents}.</p>
 */
@RestController
@RequestMapping("/api/v1/orders/{orderId}/incidents")
@Tag(name = "Incidenti", description = "Apertura e lettura delle contestazioni di un ordine")
public class OrderIncidentsController {

    private final IncidentService incidentService;

    public OrderIncidentsController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @PostMapping
    ResponseEntity<IncidentDetailResponse> create(@PathVariable UUID orderId,
                                                  @Valid @RequestBody CreateIncidentRequest request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        IncidentDetailResponse created =
                incidentService.create(orderId, request, CurrentActor.from(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/incidents/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    List<IncidentSummaryResponse> list(@PathVariable UUID orderId,
                                       @AuthenticationPrincipal Jwt jwt) {
        return incidentService.listOfOrder(orderId, CurrentActor.from(jwt));
    }
}
