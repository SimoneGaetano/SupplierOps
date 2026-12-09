package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il fornitore indicato non è fra i destinatari della richiesta di offerta.
 *
 * <p>Solo chi è stato invitato può rispondere: un'offerta registrata per un fornitore esterno
 * all'elenco sarebbe un documento che nessuno ha chiesto.</p>
 */
public class SupplierNotInvitedException extends ApiException {

    public SupplierNotInvitedException(String supplierName, String rfqNumber) {
        super(HttpStatus.CONFLICT, ApiErrorCode.SUPPLIER_NOT_INVITED,
                "Il fornitore " + supplierName + " non è invitato alla richiesta di offerta " + rfqNumber);
    }
}
