package com.supplierops.supplier.web;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.supplierops.common.pagination.PageRequests;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.supplier.dto.CreateSupplierContactRequest;
import com.supplierops.supplier.dto.CreateSupplierRequest;
import com.supplierops.supplier.dto.SupplierContactResponse;
import com.supplierops.supplier.dto.SupplierDetailResponse;
import com.supplierops.supplier.dto.SupplierResponse;
import com.supplierops.supplier.dto.UpdateSupplierContactRequest;
import com.supplierops.supplier.dto.UpdateSupplierRequest;
import com.supplierops.supplier.service.SupplierContactService;
import com.supplierops.supplier.service.SupplierService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Fornitori e contatti del fornitore.
 *
 * <p>Il controller è sottile: valida il formato dell'input, traduce i parametri di paginazione e
 * delega al service. Non esiste {@code DELETE} sul fornitore — si disattiva con un PATCH — mentre
 * il {@code DELETE} del contatto è previsto: i contatti sono l'unica entity di dominio
 * cancellabile.</p>
 *
 * <p>La lettura è consentita a tutti i ruoli autenticati; la scrittura è riservata a
 * {@code PROCUREMENT_MANAGER} e {@code BUYER} dalle regole di sicurezza.</p>
 */
@RestController
@RequestMapping("/api/v1/suppliers")
@Tag(name = "Fornitori", description = "Anagrafica fornitori e contatti; disattivazione al posto della cancellazione")
public class SupplierController {

    /** Campi su cui è ammesso ordinare: qualunque altro valore produce un 400. */
    private static final Set<String> SORTABLE_PROPERTIES =
            Set.of("name", "vatNumber", "city", "countryCode", "active", "createdAt");

    /** Ordinamento applicato quando il client non passa {@code ?sort=}. */
    private static final String DEFAULT_SORT = "name,asc";

    private final SupplierService supplierService;
    private final SupplierContactService contactService;

    public SupplierController(SupplierService supplierService, SupplierContactService contactService) {
        this.supplierService = supplierService;
        this.contactService = contactService;
    }

    @GetMapping
    PageResponse<SupplierResponse> list(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size,
                                        @RequestParam(required = false) String sort,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) Boolean active) {
        return supplierService.list(PageRequests.from(page, size, sort, DEFAULT_SORT, SORTABLE_PROPERTIES),
                q, active);
    }

    @GetMapping("/{id}")
    SupplierDetailResponse get(@PathVariable UUID id) {
        return supplierService.get(id);
    }

    @PostMapping
    ResponseEntity<SupplierResponse> create(@Valid @RequestBody CreateSupplierRequest request) {
        SupplierResponse created = supplierService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** Modifica parziale: è anche il modo per disattivare ({@code active=false}) e riattivare. */
    @PatchMapping("/{id}")
    SupplierResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateSupplierRequest request) {
        return supplierService.update(id, request);
    }

    @PostMapping("/{id}/contacts")
    ResponseEntity<SupplierContactResponse> addContact(@PathVariable UUID id,
                                                        @Valid @RequestBody CreateSupplierContactRequest request) {
        SupplierContactResponse created = contactService.add(id, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{contactId}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PatchMapping("/{id}/contacts/{contactId}")
    SupplierContactResponse updateContact(@PathVariable UUID id, @PathVariable UUID contactId,
                                           @Valid @RequestBody UpdateSupplierContactRequest request) {
        return contactService.update(id, contactId, request);
    }

    @DeleteMapping("/{id}/contacts/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteContact(@PathVariable UUID id, @PathVariable UUID contactId) {
        contactService.delete(id, contactId);
    }
}
