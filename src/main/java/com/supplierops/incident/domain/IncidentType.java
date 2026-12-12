package com.supplierops.incident.domain;

import java.util.Locale;

/**
 * Natura di una contestazione di procurement.
 *
 * <p>Insieme chiuso, come le unità di misura: si estende con una migrazione che aggiorna anche il
 * vincolo {@code ck_incident_type} del database. I valori bastano a distinguere i problemi che
 * capitano davvero in un acquisto — ritardo, quantità mancante, merce danneggiata, articolo errato —
 * più una voce generica, perché un elenco chiuso senza valvola di sfogo costringe a scegliere il
 * tipo sbagliato.</p>
 */
public enum IncidentType {

    /** La merce è arrivata dopo il termine atteso. */
    LATE_DELIVERY,

    /** È arrivata una quantità inferiore a quella dichiarata nella consegna o attesa. */
    SHORT_QUANTITY,

    /** La merce è arrivata danneggiata e non è utilizzabile. */
    DAMAGED_GOODS,

    /** È arrivato un articolo diverso da quello ordinato. */
    WRONG_ITEM,

    /** Contestazione che non rientra nelle precedenti. */
    OTHER;

    /**
     * Regex per la validazione del DTO.
     *
     * <p>Il tipo arriva come stringa e non come enum perché un valore sconosciuto deve produrre un
     * errore di validazione sul campo {@code type} (con {@code errors[]}), non un errore di
     * deserializzazione dell'intero corpo: il client deve poter capire quale campo è sbagliato.</p>
     */
    public static final String INPUT_PATTERN =
            "(?i)(LATE_DELIVERY|SHORT_QUANTITY|DAMAGED_GOODS|WRONG_ITEM|OTHER)";

    /** Converte il valore validato in enum; il chiamante lo invoca dopo la Bean Validation. */
    public static IncidentType parse(String value) {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
