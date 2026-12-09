package com.supplierops.offer.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/**
 * Selezione dell'offerta vincitrice di una richiesta di offerta.
 *
 * <p>Il corpo contiene solo l'offerta scelta: lo stato della richiesta, quello delle altre offerte
 * e l'istante dell'aggiudicazione li decide il server nella stessa transazione.</p>
 *
 * @param offerId offerta da aggiudicare, deve appartenere alla richiesta indicata nel percorso
 */
public record SelectOfferRequest(
        @NotNull(message = "L'offerta da selezionare è obbligatoria")
        UUID offerId) {
}
