package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Lo stesso fornitore compare due volte tra i destinatari della richiesta di offerta.
 *
 * <p>La chiave primaria {@code (rfq_id, supplier_id)} lo impedisce anche nel database; il service
 * intercetta il caso prima del salvataggio per rispondere con un codice dedicato.</p>
 */
public class DuplicateRfqInvitedSupplierException extends ApiException {

    public DuplicateRfqInvitedSupplierException(String supplierName) {
        super(HttpStatus.CONFLICT, ApiErrorCode.DUPLICATE_RFQ_INVITED_SUPPLIER,
                "Il fornitore " + supplierName + " è già invitato alla richiesta di offerta");
    }
}
