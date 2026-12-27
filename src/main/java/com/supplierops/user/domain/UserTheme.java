package com.supplierops.user.domain;

/**
 * Preferenza di aspetto dell'interfaccia: chiaro, scuro o sistema (segue il sistema operativo).
 *
 * <p>I nomi coincidono con il vincolo {@code ck_user_preferences_theme} della tabella
 * {@code user_preferences}: aggiungere un valore richiede una migrazione. Il valore salvato è
 * solo la preferenza dell'utente; il tema effettivamente applicato lo decide il client, che per
 * {@link #SYSTEM} guarda {@code prefers-color-scheme}.</p>
 */
public enum UserTheme {

    /** Tema chiaro, indipendente dal sistema operativo. */
    LIGHT,

    /** Tema scuro, indipendente dal sistema operativo. */
    DARK,

    /** Segue la preferenza del sistema operativo. */
    SYSTEM
}
