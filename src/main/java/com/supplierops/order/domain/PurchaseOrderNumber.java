package com.supplierops.order.domain;

import java.util.Locale;

/**
 * Numero leggibile di un ordine d'acquisto: {@code PO-<anno>-<6 cifre>}.
 *
 * <p>Il numero è il modo in cui si parla dell'ordine al fornitore e in azienda ("PO-2026-000042"):
 * un UUID non è utilizzabile a voce né in una email. Il progressivo arriva da una sequence
 * PostgreSQL, quindi non dipende dal numero di righe già scritte e non richiede di leggere il
 * massimo esistente; il prezzo da pagare è che un rollback consuma il valore e lascia un buco nella
 * sequenza.</p>
 *
 * <p>Il progressivo è unico per tutte le annualità: il numero resta comunque univoco grazie al
 * vincolo {@code unique (number)}. Le sei cifre sono un limite dichiarato: superato il milione il
 * formato non sarebbe più rispettato, e il vincolo {@code ck_purchase_order_number} lo
 * rifiuterebbe.</p>
 */
public final class PurchaseOrderNumber {

    /** Prefisso fisso del numero. */
    public static final String PREFIX = "PO";

    /** Valore massimo rappresentabile con sei cifre. */
    public static final long MAX_SEQUENCE_VALUE = 999_999L;

    private PurchaseOrderNumber() {
    }

    /**
     * Compone il numero a partire dall'anno e dal progressivo.
     *
     * @param year anno solare dell'emissione, quattro cifre
     * @param sequence valore restituito dalla sequence, da 1 a {@value #MAX_SEQUENCE_VALUE}
     * @return numero nel formato {@code PO-<anno>-<6 cifre>}
     * @throws IllegalArgumentException se l'anno non ha quattro cifre
     * @throws IllegalStateException se il progressivo è fuori intervallo: la sequence è esaurita
     */
    public static String format(int year, long sequence) {
        if (year < 1000 || year > 9999) {
            throw new IllegalArgumentException("Anno non valido per il numero dell'ordine: " + year);
        }
        if (sequence < 1 || sequence > MAX_SEQUENCE_VALUE) {
            throw new IllegalStateException("Progressivo dell'ordine fuori intervallo (1-"
                    + MAX_SEQUENCE_VALUE + "): " + sequence);
        }
        return PREFIX + "-" + year + "-" + String.format(Locale.ROOT, "%06d", sequence);
    }
}
