package com.supplierops.common.number;

import java.util.Locale;

/**
 * Numero leggibile di un documento di business: {@code <prefisso>-<anno>-<6 cifre>}.
 *
 * <p>Il numero è il modo in cui si parla di un documento a voce e in una email ("RFQ-2026-000042",
 * "PO-2026-000001"): un UUID non è utilizzabile. Il progressivo arriva da una sequence PostgreSQL,
 * quindi non dipende dal numero di righe già scritte e non richiede di leggere il massimo esistente;
 * il prezzo da pagare è che un rollback consuma il valore e lascia un buco nella sequenza.</p>
 *
 * <p>Il progressivo è unico per tutte le annualità: il numero resta comunque univoco grazie al
 * vincolo {@code unique (number)} di ogni tabella. Le sei cifre sono un limite dichiarato: superato
 * il milione il formato non sarebbe più rispettato, e i {@code check} del database lo
 * rifiuterebbero.</p>
 *
 * <p>Vive in {@code common} perché richieste di offerta e ordini condividono la stessa forma:
 * tenere due classi gemelle significava correggere due volte lo stesso formato. Il prefisso lo
 * sceglie il documento che emette il numero.</p>
 */
public final class BusinessNumber {

    /** Valore massimo rappresentabile con sei cifre. */
    public static final long MAX_SEQUENCE_VALUE = 999_999L;

    private BusinessNumber() {
    }

    /**
     * Compone il numero a partire dal prefisso del documento, dall'anno e dal progressivo.
     *
     * @param prefix prefisso del documento (per esempio {@code RFQ} o {@code PO}), non vuoto
     * @param year anno solare dell'emissione, quattro cifre
     * @param sequence valore restituito dalla sequence, da 1 a {@value #MAX_SEQUENCE_VALUE}
     * @return numero nel formato {@code <prefisso>-<anno>-<6 cifre>}
     * @throws IllegalArgumentException se il prefisso è vuoto o l'anno non ha quattro cifre
     * @throws IllegalStateException se il progressivo è fuori intervallo: la sequence è esaurita
     */
    public static String format(String prefix, int year, long sequence) {
        if (prefix == null || prefix.isBlank()) {
            throw new IllegalArgumentException("Prefisso mancante per il numero del documento");
        }
        if (year < 1000 || year > 9999) {
            throw new IllegalArgumentException(
                    "Anno non valido per il numero " + prefix + ": " + year);
        }
        if (sequence < 1 || sequence > MAX_SEQUENCE_VALUE) {
            throw new IllegalStateException("Progressivo " + prefix + " fuori intervallo (1-"
                    + MAX_SEQUENCE_VALUE + "): " + sequence);
        }
        return prefix.trim() + "-" + year + "-" + String.format(Locale.ROOT, "%06d", sequence);
    }
}
