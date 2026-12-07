package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/** SKU già presente in catalogo: conflitto con il vincolo unico di {@code product}. */
public class SkuAlreadyExistsException extends ApiException {

    public SkuAlreadyExistsException(String sku) {
        super(HttpStatus.CONFLICT, ApiErrorCode.PRODUCT_SKU_ALREADY_EXISTS,
                "Esiste già un prodotto con SKU " + sku);
    }
}
