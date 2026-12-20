package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * L'operazione richiesta lascerebbe il sistema senza amministratori attivi.
 *
 * <p>Vale sia per la disattivazione sia per la rimozione del ruolo {@code ADMIN}: senza un
 * amministratore attivo nessuno può più gestire utenti, ruoli e accessi. Un secondo amministratore
 * attivo rende l'operazione possibile.</p>
 */
public class LastAdminProtectedException extends ApiException {

    public LastAdminProtectedException() {
        super(HttpStatus.CONFLICT, ApiErrorCode.LAST_ADMIN_PROTECTED,
                "L'operazione lascerebbe il sistema senza amministratori attivi");
    }
}
