package com.supplierops.user.domain;

/**
 * Ruoli applicativi previsti dalla matrice dei permessi.
 *
 * <p>Il ruolo è un'etichetta di autorizzazione, non un permesso completo: le regole per risorsa e
 * operazione vivono nella configurazione di sicurezza e nei service dei singoli moduli. I nomi
 * coincidono con i valori ammessi dal vincolo {@code ck_user_roles_role} nel database.</p>
 */
public enum UserRole {

    /** Amministrazione utenti e accesso amministrativo. */
    ADMIN,

    /** Supervisione del procurement e approvazioni. */
    PROCUREMENT_MANAGER,

    /** Gestione operativa dei dati nei limiti dell'ambito "record propri". */
    BUYER,

    /** Consultazione in sola lettura. */
    VIEWER
}
