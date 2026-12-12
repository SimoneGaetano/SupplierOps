package com.supplierops.delivery.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Registrazione di una consegna.
 *
 * <p>Il payload contiene <strong>solo</strong> ciò che il client può sapere: le quantità arrivate e
 * le note. Restano fuori la data (è l'istante della registrazione), l'utente che riceve (è quello
 * autenticato) e lo stato di adempimento dell'ordine (si ricava dalle quantità). Per questo non
 * esiste un campo {@code fulfillmentStatus}: accettarlo permetterebbe di dichiarare ricevuto un
 * ordine con righe incomplete.</p>
 *
 * <p>Una consegna senza righe non è una consegna: {@code @NotEmpty} lo rende un errore di formato
 * sul campo {@code lines}, non una registrazione vuota da scoprire più tardi.</p>
 *
 * @param lines righe consegnate, almeno una
 * @param note annotazione facoltativa sulla consegna
 */
public record CreateDeliveryRequest(
        @NotEmpty(message = "Una consegna deve avere almeno una riga")
        List<@Valid DeliveryLineRequest> lines,

        @Size(max = 1000, message = "La nota non può superare 1000 caratteri")
        String note) {
}
