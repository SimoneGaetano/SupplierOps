package com.supplierops.common.search;

import java.util.Locale;

/**
 * Costruzione del termine di ricerca usato dalle query {@code like}.
 *
 * <p>Un client che cerca {@code 50%} si aspetta di trovare il testo "50%", non tutte le righe che
 * iniziano con "50": senza escaping i caratteri jolly di SQL ({@code %} e {@code _}) verrebbero
 * interpretati, e la ricerca diventerebbe imprevedibile. Qui il termine viene portato in minuscolo,
 * ripulito dagli spazi esterni e privato del significato speciale dei caratteri jolly, così il
 * valore è sempre trattato come testo.</p>
 *
 * <p>Il carattere di escape è {@code !} e non la barra rovesciata: la barra è a sua volta un
 * carattere speciale nelle stringhe Java e in alcuni dialetti SQL, e scrivere l'escape corretto
 * diventa un esercizio di doppie barre. Nelle query il termine si usa con
 * {@code like :q escape '!'}, esattamente lo stesso carattere di {@link #ESCAPE_CHARACTER}.</p>
 */
public final class SearchTerm {

    /** Carattere di escape da dichiarare nelle query con {@code escape '!'}. */
    public static final char ESCAPE_CHARACTER = '!';

    private SearchTerm() {
    }

    /**
     * Termine per {@code like}: {@code null} quando non c'è nulla da cercare, altrimenti il testo
     * in minuscolo racchiuso tra due caratteri jolly.
     *
     * @param q testo cercato dall'utente, può essere {@code null} o vuoto
     * @return {@code null} se il testo è assente, altrimenti {@code %testo%} con {@code %} e
     *     {@code _} resi letterali
     */
    public static String like(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        return "%" + escape(q) + "%";
    }

    /**
     * Termine per {@code like} che deve comparire <strong>all'inizio</strong> del testo.
     *
     * <p>Stesso escaping di {@link #like(String)}, senza il jolly iniziale: con
     * {@code like :prefisso escape '!'} si selezionano solo i valori che iniziano con il testo
     * cercato. Serve alla ricerca globale per mettere davanti chi inizia con il termine, prima di
     * chi lo contiene altrove. Anche qui il testo digitato resta testo: un termine come {@code 50%}
     * diventa {@code 50!%%}, non un jolly.</p>
     *
     * @param q testo cercato dall'utente, può essere {@code null} o vuoto
     * @return {@code null} se il testo è assente, altrimenti {@code testo%} con i jolly resi
     *     letterali
     */
    public static String prefix(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        return escape(q) + "%";
    }

    /** Normalizza il testo e rende letterali i caratteri jolly e l'escape stesso. */
    private static String escape(String q) {
        return q.trim()
                .toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}
