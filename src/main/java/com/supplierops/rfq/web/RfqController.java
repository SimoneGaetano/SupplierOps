package com.supplierops.rfq.web;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.supplierops.common.pagination.PageRequests;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.rfq.domain.RfqStatus;
import com.supplierops.rfq.dto.CreateRfqRequest;
import com.supplierops.rfq.dto.ReplaceRfqLinesRequest;
import com.supplierops.rfq.dto.ReplaceRfqSuppliersRequest;
import com.supplierops.rfq.dto.RfqDetailResponse;
import com.supplierops.rfq.dto.RfqResponse;
import com.supplierops.rfq.dto.UpdateRfqRequest;
import com.supplierops.rfq.service.RfqService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Richieste di offerta.
 *
 * <p>Il controller è sottile: traduce i parametri di paginazione, valida il formato dell'input,
 * ricava l'attore dal token e delega al service. Lo stato non è mai un campo scrivibile dal
 * client: i cambiamenti passano dalle sotto-risorse di azione {@code /send}, {@code /close} e
 * {@code /cancel}, così ogni transizione ha un nome e un controllo.</p>
 *
 * <p>Righe e destinatari si sostituiscono per intero con un {@code PUT}: una sola semantica,
 * nessun endpoint di aggiunta e rimozione. La scrittura è riservata a chi gestisce il procurement
 * dalle regole di sicurezza; l'ambito "record propri" del buyer è applicato nel service.</p>
 */
@RestController
@RequestMapping("/api/v1/rfqs")
@Tag(name = "Richieste di offerta", description = "Bozza, righe, fornitori invitati, invio, chiusura e annullamento delle RFQ")
public class RfqController {

    /** Campi su cui è ammesso ordinare: qualunque altro valore produce un 400. */
    private static final Set<String> SORTABLE_PROPERTIES =
            Set.of("number", "title", "status", "dueDate", "createdAt");

    /** Ordinamento applicato quando il client non passa {@code ?sort=}. */
    private static final String DEFAULT_SORT = "createdAt,desc";

    private final RfqService rfqService;

    public RfqController(RfqService rfqService) {
        this.rfqService = rfqService;
    }

    @GetMapping
    PageResponse<RfqResponse> list(@RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size,
                                   @RequestParam(required = false) String sort,
                                   @RequestParam(required = false) String q,
                                   @RequestParam(required = false) RfqStatus status,
                                   @AuthenticationPrincipal Jwt jwt) {
        return rfqService.list(
                PageRequests.from(page, size, sort, DEFAULT_SORT, SORTABLE_PROPERTIES),
                q, status, CurrentActor.from(jwt));
    }

    @GetMapping("/{id}")
    RfqDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return rfqService.get(id, CurrentActor.from(jwt));
    }

    @PostMapping
    ResponseEntity<RfqDetailResponse> create(@Valid @RequestBody CreateRfqRequest request,
                                             @AuthenticationPrincipal Jwt jwt) {
        RfqDetailResponse created = rfqService.create(request, CurrentActor.from(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    RfqDetailResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateRfqRequest request,
                             @AuthenticationPrincipal Jwt jwt) {
        return rfqService.update(id, request, CurrentActor.from(jwt));
    }

    @PutMapping("/{id}/lines")
    RfqDetailResponse replaceLines(@PathVariable UUID id,
                                   @Valid @RequestBody ReplaceRfqLinesRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return rfqService.replaceLines(id, request, CurrentActor.from(jwt));
    }

    @PutMapping("/{id}/suppliers")
    RfqDetailResponse replaceSuppliers(@PathVariable UUID id,
                                      @Valid @RequestBody ReplaceRfqSuppliersRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return rfqService.replaceSuppliers(id, request, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/send")
    RfqDetailResponse send(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return rfqService.send(id, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/close")
    RfqDetailResponse close(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return rfqService.close(id, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/cancel")
    RfqDetailResponse cancel(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return rfqService.cancel(id, CurrentActor.from(jwt));
    }
}
