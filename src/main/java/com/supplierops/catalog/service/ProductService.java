package com.supplierops.catalog.service;

import java.util.Locale;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.catalog.domain.Product;
import com.supplierops.catalog.domain.UnitOfMeasure;
import com.supplierops.catalog.dto.CreateProductRequest;
import com.supplierops.catalog.dto.ProductResponse;
import com.supplierops.catalog.dto.UpdateProductRequest;
import com.supplierops.catalog.repository.ProductRepository;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.error.SkuAlreadyExistsException;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.search.SearchTerm;

/**
 * Casi d'uso sul catalogo prodotti: creazione, ricerca, dettaglio e modifica.
 *
 * <p>Le regole sono poche e volutamente esplicite: SKU obbligatorio, unico e normalizzato — spazi
 * esterni rimossi e maiuscolo, come la partita IVA del fornitore —, unità di misura nell'insieme
 * chiuso ammesso, nessun prezzo (il prezzo appartiene alle offerte). Il prodotto non si cancella:
 * {@code active = false} lo toglie dai nuovi flussi ma lascia intatto lo storico.</p>
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper mapper;

    public ProductService(ProductRepository productRepository, ProductMapper mapper) {
        this.productRepository = productRepository;
        this.mapper = mapper;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        String sku = normalizeSku(request.sku());
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new SkuAlreadyExistsException(sku);
        }
        Product product = new Product(sku, request.name().trim(),
                UnitOfMeasure.parse(request.unitOfMeasure()));
        product.changeDescription(textOrNull(request.description()));
        return mapper.toResponse(productRepository.save(product));
    }

    /**
     * Ricerca paginata: {@code q} filtra su nome e SKU, {@code active} sullo stato,
     * {@code unitOfMeasure} sull'unità di misura. Un filtro assente non restringe il risultato.
     */
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(Pageable pageable, String q, Boolean active,
                                              UnitOfMeasure unitOfMeasure) {
        return PageResponse.of(productRepository.search(SearchTerm.like(q), active, unitOfMeasure, pageable)
                .map(mapper::toResponse));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(UUID productId) {
        return mapper.toResponse(getById(productId));
    }

    @Transactional
    public ProductResponse update(UUID productId, UpdateProductRequest request) {
        Product product = getById(productId);
        if (request.sku() != null) {
            String sku = normalizeSku(request.sku());
            if (productRepository.existsBySkuIgnoreCaseAndIdNot(sku, productId)) {
                throw new SkuAlreadyExistsException(sku);
            }
            product.changeSku(sku);
        }
        if (request.name() != null) {
            product.rename(request.name().trim());
        }
        if (request.description() != null) {
            product.changeDescription(textOrNull(request.description()));
        }
        if (request.unitOfMeasure() != null) {
            product.changeUnitOfMeasure(UnitOfMeasure.parse(request.unitOfMeasure()));
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }
        return mapper.toResponse(productRepository.save(product));
    }

    /** Anche il prodotto disattivato resta leggibile: serve a interpretare lo storico. */
    @Transactional(readOnly = true)
    public Product getById(UUID productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Prodotto non trovato"));
    }

    /**
     * SKU canonico: spazi esterni rimossi e maiuscolo.
     *
     * <p>Lo SKU è il codice con cui si cerca un articolo: " ab-123 " e "AB-123" devono essere lo
     * stesso prodotto, sia per il controllo di unicità sia per chi legge la risposta. La ricerca
     * resta insensibile alle maiuscole perché il confronto è già su {@code lower(sku)}. I prodotti
     * salvati prima di questa regola non si riscrivono: il controllo di unicità ignora comunque le
     * maiuscole, quindi un codice storico in minuscolo non può essere duplicato.</p>
     */
    private static String normalizeSku(String rawSku) {
        return rawSku.trim().toUpperCase(Locale.ROOT);
    }

    private static String textOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
