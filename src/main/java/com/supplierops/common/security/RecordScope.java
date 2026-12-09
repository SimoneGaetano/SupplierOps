package com.supplierops.common.security;

import java.util.UUID;

import com.supplierops.user.domain.UserRole;

/**
 * Regola condivisa dell'ambito "record propri" sui documenti transazionali.
 *
 * <p>Il buyer operativo vede e modifica solo i documenti che ha creato; procurement manager,
 * amministratore e viewer hanno visibilità completa. Il valore restituito è il filtro da passare
 * alla query: {@code null} significa "nessun filtro", quindi tutte le righe. La decisione sta nel
 * service, la query la applica — un controllo dopo il caricamento non distinguerebbe "non esiste"
 * da "non è tuo", e il client meriterebbe due risposte diverse per lo stesso nulla.</p>
 *
 * <p>Vive in {@code common} perché la stessa regola serve alle richieste di offerta, alle offerte
 * e, in seguito, agli ordini: duplicarla in ogni modulo significherebbe poterla sbagliare in uno
 * solo di essi.</p>
 */
public final class RecordScope {

    private RecordScope() {
    }

    /**
     * @param actor utente autenticato
     * @return identificativo da usare come filtro {@code created_by}, oppure {@code null} per
     *     visibilità completa
     */
    public static UUID ownerId(CurrentActor actor) {
        boolean globalVisibility = actor.hasRole(UserRole.PROCUREMENT_MANAGER.name())
                || actor.hasRole(UserRole.ADMIN.name())
                || actor.hasRole(UserRole.VIEWER.name());
        return actor.hasRole(UserRole.BUYER.name()) && !globalVisibility ? actor.id() : null;
    }
}
