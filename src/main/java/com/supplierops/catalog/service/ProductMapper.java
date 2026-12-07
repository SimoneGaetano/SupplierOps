package com.supplierops.catalog.service;

import org.springframework.stereotype.Component;

import com.supplierops.catalog.domain.Product;
import com.supplierops.catalog.dto.ProductResponse;

/** Conversione entity → DTO del modulo catalogo. */
@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(product.getId(), product.getSku(), product.getName(),
                product.getDescription(), product.getUnitOfMeasure(), product.isActive(),
                product.getCreatedAt(), product.getUpdatedAt());
    }
}
