package com.supplierops.incident.web;

import java.util.Set;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.common.pagination.PageRequests;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.domain.IncidentType;
import com.supplierops.incident.dto.IncidentDetailResponse;
import com.supplierops.incident.dto.IncidentResolutionRequest;
import com.supplierops.incident.dto.IncidentSummaryResponse;
import com.supplierops.incident.service.IncidentService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Contestazioni viste dalla propria risorsa: elenco, dettaglio e chiusura.
 *
 * <p>Il controller è sottile: traduce la paginazione, valida il formato, ricava l'attore dal token e
 * delega. Lo stato non è mai un campo scrivibile: si chiude con una delle due azioni
 * {@code /resolve} e {@code /reject}, che richiedono entrambe una nota e hanno un codice di errore
 * proprio quando manca.</p>
 *
 * <p>Non esiste un {@code DELETE} né un {@code PUT}: la contestazione si apre con un testo e si
 * chiude con una nota, e resta leggibile perché fa parte della storia dell'ordine.</p>
 */
@RestController
@RequestMapping("/api/v1/incidents")
@Tag(name = "Incidenti", description = "Elenco, dettaglio e chiusura delle contestazioni con nota obbligatoria")
public class IncidentController {

    /** Campi su cui è ammesso ordinare: qualunque altro valore produce un 400. */
    private static final Set<String> SORTABLE_PROPERTIES =
            Set.of("openedAt", "resolvedAt", "status", "type");

    /** Ordinamento applicato quando il client non passa {@code ?sort=}. */
    private static final String DEFAULT_SORT = "openedAt,desc";

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    PageResponse<IncidentSummaryResponse> list(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               @RequestParam(required = false) String sort,
                                               @RequestParam(required = false) UUID orderId,
                                               @RequestParam(required = false) IncidentStatus status,
                                               @RequestParam(required = false) IncidentType type,
                                               @AuthenticationPrincipal Jwt jwt) {
        return incidentService.list(
                PageRequests.from(page, size, sort, DEFAULT_SORT, SORTABLE_PROPERTIES),
                orderId, status, type, CurrentActor.from(jwt));
    }

    @GetMapping("/{id}")
    IncidentDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return incidentService.get(id, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/resolve")
    IncidentDetailResponse resolve(@PathVariable UUID id,
                                   @Valid @RequestBody IncidentResolutionRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return incidentService.resolve(id, request, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/reject")
    IncidentDetailResponse reject(@PathVariable UUID id,
                                  @Valid @RequestBody IncidentResolutionRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return incidentService.reject(id, request, CurrentActor.from(jwt));
    }
}
