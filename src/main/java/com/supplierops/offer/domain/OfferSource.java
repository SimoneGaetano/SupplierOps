package com.supplierops.offer.domain;

/**
 * Provenienza di un'offerta: chi l'ha fatta nascere.
 *
 * <p>Non è uno stato e non cambia: un'offerta registrata a mano resta {@link #MANUAL} anche se
 * l'operatore l'ha compilata copiando un PDF, e una bozza creata dall'endpoint di intake resta
 * {@link #INTAKE} anche dopo la presentazione. La presentazione è sempre un atto del buyer: la
 * provenienza dice da dove sono arrivati i dati, non chi li ha confermati.</p>
 *
 * <p>I valori coincidono con il vincolo {@code ck_offer_source} del database.</p>
 */
public enum OfferSource {

    /** Registrata da un operatore con l'API normale. */
    MANUAL,

    /** Creata dall'endpoint di intake a partire dai dati estratti da un documento commerciale. */
    INTAKE
}
