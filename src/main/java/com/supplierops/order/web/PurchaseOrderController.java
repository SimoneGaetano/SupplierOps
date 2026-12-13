package com.supplierops.order.web;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.supplierops.common.pagination.PageRequests;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.order.domain.OrderStatus;
import com.supplierops.order.dto.CreateOrderRequest;
import com.supplierops.order.dto.OrderDetailResponse;
import com.supplierops.order.dto.OrderSummaryResponse;
import com.supplierops.order.dto.RejectOrderRequest;
import com.supplierops.order.service.PurchaseOrderService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Ordini d'acquisto: creazione dall'offerta selezionata, elenco, dettaglio e ciclo di approvazione.
 *
 * <p>Il controller è sottile: traduce i parametri di paginazione, valida il formato dell'input,
 * ricava l'attore dal token e delega al service. Gli stati non sono mai campi scrivibili: i
 * cambiamenti passano dalle sotto-risorse di azione {@code /submit}, {@code /approve},
 * {@code /reject} e {@code /cancel}, così ogni transizione ha un nome e un controllo.</p>
 *
 * <p>Non esiste un {@code PUT} né un {@code DELETE}: l'ordine copia i valori alla creazione e non si
 * modifica; un ordine non più desiderato si annulla e resta leggibile.</p>
 */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Ordini", description = "Creazione dall'offerta selezionata, invio in approvazione, approvazione, rifiuto e annullamento")
public class PurchaseOrderController {

    /** Campi su cui è ammesso ordinare: qualunque altro valore produce un 400. */
    private static final Set<String> SORTABLE_PROPERTIES =
            Set.of("number", "status", "totalAmount", "createdAt");

    /** Ordinamento applicato quando il client non passa {@code ?sort=}. */
    private static final String DEFAULT_SORT = "createdAt,desc";

    private final PurchaseOrderService orderService;

    public PurchaseOrderController(PurchaseOrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    PageResponse<OrderSummaryResponse> list(@RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            @RequestParam(required = false) String sort,
                                            @RequestParam(required = false) String q,
                                            @RequestParam(required = false) OrderStatus status,
                                            @AuthenticationPrincipal Jwt jwt) {
        return orderService.list(
                PageRequests.from(page, size, sort, DEFAULT_SORT, SORTABLE_PROPERTIES),
                q, status, CurrentActor.from(jwt));
    }

    @GetMapping("/{id}")
    OrderDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return orderService.get(id, CurrentActor.from(jwt));
    }

    @PostMapping
    ResponseEntity<OrderDetailResponse> create(@Valid @RequestBody CreateOrderRequest request,
                                               @AuthenticationPrincipal Jwt jwt) {
        OrderDetailResponse created = orderService.create(request, CurrentActor.from(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/{id}/submit")
    OrderDetailResponse submit(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return orderService.submit(id, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/approve")
    OrderDetailResponse approve(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return orderService.approve(id, CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/reject")
    OrderDetailResponse reject(@PathVariable UUID id,
                               @Valid @RequestBody RejectOrderRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return orderService.reject(id, request.reason(), CurrentActor.from(jwt));
    }

    @PostMapping("/{id}/cancel")
    OrderDetailResponse cancel(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return orderService.cancel(id, CurrentActor.from(jwt));
    }
}
