package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Due contatti primari per lo stesso fornitore.
 *
 * <p>L'invariante "al più un contatto primario" è garantita dal service, che toglie il flag al
 * precedente. Questo errore copre il caso in cui due richieste concorrenti provano a impostare un
 * primario nello stesso istante: è l'indice unico parziale del database a fermare la seconda e il
 * conflitto viene tradotto qui.</p>
 */
public class DuplicatePrimaryContactException extends ApiException {

    public DuplicatePrimaryContactException() {
        super(HttpStatus.CONFLICT, ApiErrorCode.DUPLICATE_PRIMARY_CONTACT,
                "Il fornitore ha già un contatto primario");
    }
}
