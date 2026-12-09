package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Lo stesso prodotto compare due volte nelle righe della richiesta di offerta.
 *
 * <p>Il vincolo {@code unique (rfq_id, product_id)} lo impedisce anche nel database; il service
 * intercetta il caso prima del salvataggio per rispondere con un codice dedicato invece che con un
 * conflitto generico di integrità.</p>
 */
public class DuplicateRfqLineException extends ApiException {

    public DuplicateRfqLineException(String sku) {
        super(HttpStatus.CONFLICT, ApiErrorCode.DUPLICATE_RFQ_LINE,
                "Il prodotto " + sku + " compare più volte nella richiesta di offerta");
    }
}
