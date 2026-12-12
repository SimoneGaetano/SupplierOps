package com.supplierops.delivery.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Consegna in forma leggera, per l'elenco di un ordine.
 *
 * <p>Riporta data, numero di righe e quantità totale: sono i tre dati con cui si riconosce una
 * consegna in un elenco. Le righe non sono annidate perché una lista di consegne con tutte le righe
 * richiederebbe una query per documento; il dettaglio è una chiamata a parte.</p>
 *
 * @param id consegna
 * @param deliveredAt istante della registrazione
 * @param receivedBy utente che l'ha registrata
 * @param lineCount quante righe d'ordine sono state consegnate
 * @param totalQuantity somma delle quantità della consegna
 * @param note annotazione della consegna, se presente
 */
public record DeliverySummaryResponse(UUID id, Instant deliveredAt, UUID receivedBy, int lineCount,
                                      BigDecimal totalQuantity, String note) {
}
