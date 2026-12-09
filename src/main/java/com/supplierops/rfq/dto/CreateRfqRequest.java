package com.supplierops.rfq.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Creazione di una richiesta di offerta in bozza, con righe e destinatari annidati.
 *
 * <p>Tutto nasce in una sola operazione: se un prodotto o un fornitore non esiste, non resta nulla
 * a metà. Lo stato e il numero non sono nel payload — li decide il server.</p>
 *
 * <p>Le righe sono obbligatorie: una richiesta di offerta senza nulla da chiedere non è un
 * documento. I destinatari possono mancare e arrivare in un secondo momento con la sostituzione
 * dell'elenco; l'invio li richiede comunque.</p>
 *
 * @param title oggetto della richiesta
 * @param description descrizione facoltativa
 * @param dueDate scadenza per le offerte, obbligatoria solo all'invio
 * @param lines almeno una riga
 * @param suppliers fornitori da invitare, facoltativo
 */
public record CreateRfqRequest(
        @NotBlank(message = "Il titolo è obbligatorio")
        @Size(max = 200, message = "Il titolo non può superare 200 caratteri")
        String title,

        @Size(max = 2000, message = "La descrizione non può superare 2000 caratteri")
        String description,

        LocalDate dueDate,

        @NotEmpty(message = "La richiesta di offerta deve avere almeno una riga")
        @Valid
        List<RfqLineRequest> lines,

        List<UUID> suppliers) {
}
