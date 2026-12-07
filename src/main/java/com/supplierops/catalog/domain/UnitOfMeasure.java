package com.supplierops.catalog.domain;

import java.util.Locale;

/**
 * Unità di misura ammesse in catalogo.
 *
 * <p>Insieme chiuso: si estende con una migrazione che aggiorna anche il vincolo
 * {@code ck_product_unit_of_measure} del database. I valori sono gli stessi nel codice, nella
 * colonna {@code product.unit_of_measure} e nel JSON dell'API, senza etichette separate da
 * mantenere.</p>
 */
public enum UnitOfMeasure {

    /** Pezzo singolo. */
    PIECE,

    /** Chilogrammo. */
    KG,

    /** Litro. */
    LITRE,

    /** Metro. */
    METRE,

    /** Scatola. */
    BOX,

    /** Confezione. */
    PACK;

    /**
     * Regex per la validazione del DTO.
     *
     * <p>L'unità di misura arriva come stringa e non come enum perché un valore sconosciuto deve
     * produrre un errore di validazione sul campo {@code unitOfMeasure} (con {@code errors[]}),
     * non un errore di deserializzazione del corpo. L'input è accettato in qualunque combinazione
     * di maiuscole e viene normalizzato prima del salvataggio.</p>
     */
    public static final String INPUT_PATTERN = "(?i)(PIECE|KG|LITRE|METRE|BOX|PACK)";

    /** Converte il valore validato in enum; il chiamante lo invoca dopo la Bean Validation. */
    public static UnitOfMeasure parse(String value) {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
