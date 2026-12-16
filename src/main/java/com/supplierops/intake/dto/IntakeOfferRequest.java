package com.supplierops.intake.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Dati di intake già letti dal corpo della richiesta, campo per campo.
 *
 * <p>Non è il DTO del corpo HTTP: il contratto di intake ammette solo sei campi, quindi il corpo
 * arriva come albero JSON e viene letto da {@code IntakeOfferParser}, che ha il compito di
 * <strong>elencare</strong> i problemi invece di fermarsi al primo. Un {@code record} con
 * annotazioni di Bean Validation non potrebbe farlo: la validazione sintattica di Spring produce
 * {@code 400} e si ferma alla prima classe di errori, mentre qui serve un {@code 422} con tutto
 * quello che non torna.</p>
 *
 * <p>Ogni campo obbligatorio è nullable in questa forma perché "il documento non lo dice" è un
 * esito ammesso dell'estrazione: un valore mancante arriva qui come {@code null} e diventa una voce
 * di {@code errors[]}, non un valore inventato.</p>
 *
 * @param rfqNumber numero leggibile della richiesta di offerta
 * @param supplierVatNumber partita IVA del fornitore, come stampata sul documento
 * @param currency valuta dichiarata (ISO 4217)
 * @param validUntil ultimo giorno di validità dichiarato
 * @param note nota facoltativa dell'offerta
 * @param lines righe del documento, una per SKU
 */
public record IntakeOfferRequest(String rfqNumber, String supplierVatNumber, String currency,
                                 LocalDate validUntil, String note, List<IntakeOfferLine> lines) {

    /**
     * Riga del documento: SKU, prezzo unitario, tempi di consegna e nota facoltativa.
     *
     * <p>I valori numerici sono già convertiti: un prezzo non numerico o un tempo non intero non
     * arriva qui, produce un problema nel parser. I controlli di dominio (prezzo maggiore di zero,
     * tempi non negativi) restano invece al service, che li elenca insieme agli altri.</p>
     *
     * @param sku SKU del prodotto, ripulito dagli spazi
     * @param unitPrice prezzo unitario dichiarato
     * @param leadTimeDays giorni di consegna dichiarati
     * @param note nota facoltativa della riga
     */
    public record IntakeOfferLine(String sku, BigDecimal unitPrice, Integer leadTimeDays,
                                  String note) {
    }
}
