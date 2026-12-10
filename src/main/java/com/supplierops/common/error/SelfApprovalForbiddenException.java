package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Chi ha creato l'ordine ha provato ad approvarlo.
 *
 * <p>La separazione dei compiti vale anche quando il creatore è un procurement manager: il ruolo
 * abilita l'approvazione in generale, non l'approvazione dei propri ordini.</p>
 */
public class SelfApprovalForbiddenException extends ApiException {

    public SelfApprovalForbiddenException(String orderNumber) {
        super(HttpStatus.CONFLICT, ApiErrorCode.SELF_APPROVAL_FORBIDDEN,
                "Chi ha creato l'ordine " + orderNumber + " non può approvarlo: serve un altro "
                        + "procurement manager");
    }
}
