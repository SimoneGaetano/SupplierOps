package com.supplierops.catalog.web;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.supplierops.catalog.domain.UnitOfMeasure;
import com.supplierops.catalog.dto.CreateProductRequest;
import com.supplierops.catalog.dto.ProductResponse;
import com.supplierops.catalog.dto.UpdateProductRequest;
import com.supplierops.catalog.service.ProductService;
import com.supplierops.common.pagination.PageRequests;
import com.supplierops.common.pagination.PageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Catalogo prodotti.
 *
 * <p>Nessun {@code DELETE}: il prodotto si disattiva con un PATCH. La lettura è consentita a tutti
 * i ruoli autenticati, la scrittura solo a {@code PROCUREMENT_MANAGER} e {@code BUYER}. Il filtro
 * {@code unitOfMeasure} è un enum: un valore inesistente produce un 400 di validazione sul
 * parametro.</p>
 */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Prodotti", description = "Catalogo prodotti con SKU, unità di misura e stato attivo")
public class ProductController {

    /** Campi su cui è ammesso ordinare: qualunque altro valore produce un 400. */
    private static final Set<String> SORTABLE_PROPERTIES =
            Set.of("sku", "name", "unitOfMeasure", "active", "createdAt");

    /** Ordinamento applicato quando il client non passa {@code ?sort=}. */
    private static final String DEFAULT_SORT = "sku,asc";

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    PageResponse<ProductResponse> list(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @RequestParam(required = false) String sort,
                                       @RequestParam(required = false) String q,
                                       @RequestParam(required = false) Boolean active,
                                       @RequestParam(required = false) UnitOfMeasure unitOfMeasure) {
        return productService.list(
                PageRequests.from(page, size, sort, DEFAULT_SORT, SORTABLE_PROPERTIES),
                q, active, unitOfMeasure);
    }

    @GetMapping("/{id}")
    ProductResponse get(@PathVariable UUID id) {
        return productService.get(id);
    }

    @PostMapping
    ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        ProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PatchMapping("/{id}")
    ProductResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) {
        return productService.update(id, request);
    }
}
