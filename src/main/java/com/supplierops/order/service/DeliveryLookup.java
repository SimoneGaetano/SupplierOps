package com.supplierops.order.service;

import java.util.UUID;

/**
 * Informazione che vive fuori dal modulo ordini: esistono consegne registrate?
 *
 * <p>L'annullamento di un ordine deve sapere se è già arrivata della merce, ma le consegne
 * appartengono al modulo {@code delivery}. Un ordine non può leggere il repository delle consegne,
 * e il modulo delle consegne già dipende dagli ordini per registrarle: la dipendenza inversa
 * creerebbe un ciclo fra moduli (e fra bean Spring).</p>
 *
 * <p>Questo <strong>port</strong> rompe il cerchio: il modulo ordini dichiara di cosa ha bisogno e
 * il modulo consegne lo implementa, quindi la dipendenza resta {@code delivery → order}. Il
 * contratto è di sola lettura: nessuna operazione qui modifica un ordine o una consegna.</p>
 */
public interface DeliveryLookup {

    /**
     * Dice se l'ordine ha almeno una consegna registrata.
     *
     * @param orderId ordine da verificare
     * @return {@code true} se esiste almeno una consegna dell'ordine
     */
    boolean hasDeliveries(UUID orderId);
}
