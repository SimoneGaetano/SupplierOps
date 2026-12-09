package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * La stessa riga della richiesta di offerta è quotata due volte nella stessa offerta.
 *
 * <p>Il vincolo {@code unique (offer_id, rfq_line_id)} lo impedisce anche nel database; il service
 * riconosce il caso prima del salvataggio per rispondere con un codice dedicato.</p>
 */
public class DuplicateOfferLineException extends ApiException {

    public DuplicateOfferLineException(String sku) {
        super(HttpStatus.CONFLICT, ApiErrorCode.DUPLICATE_OFFER_LINE,
                "Il prodotto " + sku + " è già quotato in questa offerta");
    }
}
