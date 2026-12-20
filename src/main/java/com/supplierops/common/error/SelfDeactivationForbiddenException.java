package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Un amministratore ha provato a disattivare il proprio account.
 *
 * <p>Disattivarsi da soli chiude ogni sessione e lascia l'account senza un modo per rientrare:
 * l'operazione ammessa è quella fatta da un altro amministratore.</p>
 */
public class SelfDeactivationForbiddenException extends ApiException {

    public SelfDeactivationForbiddenException() {
        super(HttpStatus.CONFLICT, ApiErrorCode.SELF_DEACTIVATION_FORBIDDEN,
                "Un amministratore non può disattivare il proprio account: serve un altro "
                        + "amministratore");
    }
}
