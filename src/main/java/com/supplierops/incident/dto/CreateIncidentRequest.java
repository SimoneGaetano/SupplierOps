package com.supplierops.incident.dto;

import java.util.UUID;

import com.supplierops.incident.domain.IncidentType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Apertura di una contestazione.
 *
 * <p>Servono il tipo e la descrizione: un incidente senza testo non documenta nulla. Consegna e riga
 * di consegna sono facoltative — un ritardo si contesta anche senza una consegna da citare — ma se
 * indicate devono appartenere allo <strong>stesso ordine</strong>: è una verifica del service,
 * perché le foreign key da sole non sanno che l'ordine deve coincidere.</p>
 *
 * <p>Lo stato non è nel payload: un incidente nasce aperto. Accettarlo permetterebbe di registrare
 * una contestazione già chiusa, senza la nota che ne spiega l'esito.</p>
 *
 * @param type natura del problema, uno dei valori ammessi
 * @param description testo della contestazione, obbligatorio
 * @param deliveryId consegna dello stesso ordine, oppure assente
 * @param deliveryLineId riga di consegna dello stesso ordine, oppure assente
 */
public record CreateIncidentRequest(
        @NotBlank(message = "Il tipo di incidente è obbligatorio")
        @Pattern(regexp = IncidentType.INPUT_PATTERN,
                message = "Tipo non valido: ammessi LATE_DELIVERY, SHORT_QUANTITY, DAMAGED_GOODS, "
                        + "WRONG_ITEM, OTHER")
        String type,

        @NotBlank(message = "La descrizione è obbligatoria")
        @Size(max = 2000, message = "La descrizione non può superare 2000 caratteri")
        String description,

        UUID deliveryId,

        UUID deliveryLineId) {
}
