package com.supplierops.rfq.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

import com.supplierops.common.error.InvalidStateTransitionException;
import com.supplierops.common.error.RfqNotEditableException;
import com.supplierops.common.error.RfqNotSendableException;
import com.supplierops.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Richiesta di offerta: documento indirizzato a fornitori selezionati.
 *
 * <p>Il numero leggibile è assegnato alla creazione e non cambia più. La scadenza è una data di
 * calendario, obbligatoria al momento dell'invio: una bozza può non averla ancora. Nessun processo
 * automatico chiude la richiesta alla scadenza — lo stato cambia solo per un'azione esplicita.</p>
 *
 * <p>Righe e destinatari non sono collezioni dentro questa entity: vivono nelle proprie tabelle e
 * sono gestiti da repository dedicati, come i contatti del fornitore. Il documento è quindi
 * leggero da caricare e le sostituzioni delle collezioni restano esplicite.</p>
 *
 * <p>Le transizioni di stato sono validate qui: {@link #send}, {@link #close} e {@link #cancel}
 * chiedono il permesso a {@link RfqStatus} prima di modificare qualsiasi valore, così un rifiuto
 * lascia il documento esattamente com'era.</p>
 */
@Entity
@Table(name = "rfq")
public class Rfq extends AuditableEntity {

    @Column(nullable = false, length = 24)
    private String number;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RfqStatus status;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "awarded_at")
    private Instant awardedAt;

    /**
     * Versione per il locking ottimistico.
     *
     * <p>Serve alla selezione dell'offerta: se due aggiudicazioni della stessa richiesta arrivano
     * insieme, la seconda trova la riga già modificata e fallisce con un conflitto invece di
     * produrre un secondo vincitore. L'incremento è gestito da JPA a ogni aggiornamento.</p>
     */
    @Version
    @Column(nullable = false)
    private long version;

    /** Costruttore richiesto da JPA. */
    protected Rfq() {
    }

    /**
     * Crea una bozza: lo stato iniziale non è un parametro perché nessun client può sceglierlo.
     *
     * @param number numero leggibile già composto dal service
     * @param title oggetto della richiesta, già ripulito dagli spazi esterni
     * @param dueDate termine per le offerte, può mancare in bozza
     */
    public Rfq(String number, String title, LocalDate dueDate) {
        this.number = Objects.requireNonNull(number, "number");
        this.title = Objects.requireNonNull(title, "title");
        this.dueDate = dueDate;
        this.status = RfqStatus.DRAFT;
    }

    public String getNumber() {
        return number;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public RfqStatus getStatus() {
        return status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public Instant getAwardedAt() {
        return awardedAt;
    }

    /**
     * Verifica che il documento sia ancora componibile.
     *
     * @throws RfqNotEditableException se la richiesta è già stata inviata o è comunque uscita
     *     dalla bozza: da lì in poi righe, destinatari e scadenza sono congelati
     */
    public void requireEditable() {
        if (status != RfqStatus.DRAFT) {
            throw new RfqNotEditableException(number, status);
        }
    }

    public void changeTitle(String title) {
        requireEditable();
        this.title = Objects.requireNonNull(title, "title");
    }

    /** Descrizione facoltativa: {@code null} significa che non c'è. */
    public void changeDescription(String description) {
        requireEditable();
        this.description = description;
    }

    public void changeDueDate(LocalDate dueDate) {
        requireEditable();
        this.dueDate = dueDate;
    }

    /**
     * Passa la richiesta a {@link RfqStatus#SENT} registrando il momento dell'invio.
     *
     * @param today data corrente usata per il controllo della scadenza
     * @param now istante dell'invio
     * @throws InvalidStateTransitionException se la richiesta non è in bozza
     * @throws RfqNotSendableException se la scadenza manca o è già passata
     */
    public void send(LocalDate today, Instant now) {
        requireTransitionTo(RfqStatus.SENT);
        if (dueDate == null) {
            throw new RfqNotSendableException(
                    "La scadenza è obbligatoria per inviare la richiesta di offerta " + number);
        }
        if (dueDate.isBefore(today)) {
            throw new RfqNotSendableException("La scadenza della richiesta di offerta " + number
                    + " è già passata (" + dueDate + ")");
        }
        status = RfqStatus.SENT;
        sentAt = now;
    }

    /**
     * Chiude esplicitamente la raccolta delle risposte: da qui non arrivano più offerte.
     *
     * @throws InvalidStateTransitionException se la richiesta non è in stato {@code SENT}
     */
    public void close(Instant now) {
        requireTransitionTo(RfqStatus.CLOSED);
        status = RfqStatus.CLOSED;
        closedAt = now;
    }

    /**
     * Annulla la richiesta da qualunque stato non terminale.
     *
     * @throws InvalidStateTransitionException se la richiesta è già annullata o aggiudicata
     */
    public void cancel(Instant now) {
        requireTransitionTo(RfqStatus.CANCELLED);
        status = RfqStatus.CANCELLED;
        cancelledAt = now;
    }

    /**
     * Passa la richiesta a {@link RfqStatus#AWARDED} registrando il momento dell'aggiudicazione.
     *
     * <p>È l'unico modo di raggiungere lo stato: il service che seleziona l'offerta verifica stato,
     * completezza e validità dell'offerta prima di chiamare questo metodo, così un rifiuto lascia
     * il documento com'era.</p>
     *
     * @param now istante dell'aggiudicazione
     * @throws InvalidStateTransitionException se la richiesta è in bozza, annullata o già aggiudicata
     */
    public void award(Instant now) {
        requireTransitionTo(RfqStatus.AWARDED);
        status = RfqStatus.AWARDED;
        awardedAt = now;
    }

    /**
     * Verifica che la macchina a stati ammetta il passaggio a {@code target}.
     *
     * <p>È pubblico perché il service controlla lo stato <em>prima</em> di valutare le
     * precondizioni sul contenuto: inviare due volte una richiesta già inviata è un errore di
     * stato, non di completezza del documento.</p>
     *
     * @throws InvalidStateTransitionException se il passaggio non è ammesso dallo stato corrente
     */
    public void requireTransitionTo(RfqStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStateTransitionException(number, status, target);
        }
    }
}