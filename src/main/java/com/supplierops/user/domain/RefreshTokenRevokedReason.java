package com.supplierops.user.domain;

/**
 * Motivo per cui un refresh token è stato revocato.
 *
 * <p>Il motivo è registrato in {@code refresh_token.revoked_reason} e serve alla diagnosi degli
 * eventi di sicurezza: distingue una rotazione normale ({@link #ROTATED}) da un logout, da una
 * revoca esplicita delle proprie sessioni ({@link #REVOKED}), da un cambio password, da un riuso
 * sospetto ({@link #REUSE_DETECTED}) o dalla disattivazione dell'utente. I valori coincidono con
 * il vincolo {@code ck_refresh_token_revoked_reason}.</p>
 */
public enum RefreshTokenRevokedReason {

    /** Sostituito da un nuovo token della stessa famiglia durante un refresh. */
    ROTATED,

    /** Revoca esplicita tramite logout. */
    LOGOUT,

    /** Revoca esplicita dall'utente delle proprie sessioni: una sola o «tutti gli altri dispositivi». */
    REVOKED,

    /** L'utente ha cambiato password: tutte le famiglie vengono revocate. */
    PASSWORD_CHANGED,

    /** È stato presentato un token già revocato: possibile furto, la famiglia viene revocata. */
    REUSE_DETECTED,

    /** L'utente è stato disattivato da un amministratore. */
    USER_DISABLED
}
