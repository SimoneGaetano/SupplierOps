package com.supplierops.supplier.domain;

import java.util.Locale;
import java.util.regex.Pattern;

import com.supplierops.common.error.InvalidRequestException;

/**
 * Regole della partita IVA: normalizzazione e verifica del valore salvato.
 *
 * <p>La partita IVA è l'identificativo con cui un buyer cerca un fornitore, quindi non può
 * dipendere da come è stata digitata: gli spazi vengono rimossi e le lettere portate in maiuscolo
 * <strong>prima</strong> del salvataggio e del controllo di unicità. Così "it 123 456 78901" e
 * "IT12345678901" sono lo stesso fornitore sia per l'applicazione sia per il database.</p>
 *
 * <p>{@link #INPUT_PATTERN} serve alla validazione del DTO (errore sul campo {@code vatNumber});
 * {@link #requireValid} ricontrolla il valore già normalizzato, che è quello che finisce in
 * colonna. Il formato è volutamente permissivo — lettere e cifre — perché la P.IVA varia per paese
 * e una regola italiana rigida escluderebbe i fornitori esteri.</p>
 */
public final class VatNumber {

    /** Lunghezza minima del valore normalizzato. */
    public static final int MIN_LENGTH = 4;

    /** Lunghezza massima del valore normalizzato; coincide con {@code varchar(32)} della colonna. */
    public static final int MAX_LENGTH = 32;

    /**
     * Regex usata dal DTO: ammette lettere, cifre e spazi, con almeno una lettera o una cifra.
     * Il massimo di 40 caratteri lascia spazio agli spazi che la normalizzazione rimuove.
     */
    public static final String INPUT_PATTERN = "^(?=.*[A-Za-z0-9])[A-Za-z0-9 ]{4,40}$";

    private static final Pattern NORMALIZED = Pattern.compile("^[A-Z0-9]+$");

    private VatNumber() {
    }

    /** Rimuove tutti gli spazi e porta in maiuscolo; {@code null} resta {@code null}. */
    public static String normalize(String raw) {
        return raw == null ? null : raw.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /**
     * Verifica il valore già normalizzato prima di scriverlo.
     *
     * @throws InvalidRequestException se è vuoto, troppo corto, troppo lungo o contiene altro
     *     oltre a lettere e cifre
     */
    public static void requireValid(String normalized) {
        boolean valid = normalized != null
                && normalized.length() >= MIN_LENGTH
                && normalized.length() <= MAX_LENGTH
                && NORMALIZED.matcher(normalized).matches();
        if (!valid) {
            throw new InvalidRequestException("vatNumber",
                    "La partita IVA deve contenere da " + MIN_LENGTH + " a " + MAX_LENGTH
                            + " caratteri tra lettere e cifre");
        }
    }
}
