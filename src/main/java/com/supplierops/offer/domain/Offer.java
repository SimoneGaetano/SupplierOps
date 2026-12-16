package com.supplierops.offer.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

import com.supplierops.common.error.InactiveSupplierException;
import com.supplierops.common.error.InvalidStateTransitionException;
import com.supplierops.common.error.OfferExpiredException;
import com.supplierops.common.error.OfferIncompleteException;
import com.supplierops.common.error.OfferNotEditableException;
import com.supplierops.common.persistence.AuditableEntity;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.supplier.domain.Supplier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Offerta di un fornitore invitato a una richiesta di offerta.
 *
 * <p>Il documento non contiene i totali: la riga porta prezzo unitario e tempi, la quantità è
 * quella della riga della richiesta di offerta e gli importi si calcolano in lettura. Un totale
 * memorizzato potrebbe invecchiare o contraddire le righe, e il confronto non avrebbe più una base
 * comune.</p>
 *
 * <p>La validità è una data di calendario, obbligatoria alla presentazione. Non è uno stato: si
 * valuta in lettura con l'orologio dell'applicazione e impedisce di selezionare un'offerta che il
 * fornitore ha già smesso di garantire. Nessun processo pianificato cambia lo stato alla scadenza.</p>
 *
 * <p>Le righe non sono una collezione dentro l'entity: vivono in {@code offer_line}, con il proprio
 * repository, e si sostituiscono per intero. L'offerta non si cancella: si ritira
 * ({@link OfferStatus#WITHDRAWN}).</p>
 */
@Entity
@Table(name = "offer")
public class Offer extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rfq_id", nullable = false)
    private Rfq rfq;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Column(length = 1000)
    private String note;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

    @Column(name = "selected_at")
    private Instant selectedAt;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferSource source = OfferSource.MANUAL;

    /**
     * Chiave di idempotenza della chiamata di intake che ha creato la bozza: {@code null} per le
     * offerte registrate a mano. È unica nel database, quindi un retry non può produrre un duplicato.
     */
    @Column(name = "intake_reference", length = 64)
    private String intakeReference;

    /** Costruttore richiesto da JPA. */
    protected Offer() {
    }

    /**
     * Registra una bozza: lo stato iniziale non è un parametro perché nessun client può sceglierlo.
     *
     * @param rfq richiesta di offerta di appartenenza, già verificata dal service
     * @param supplier fornitore invitato che risponde
     * @param currency valuta dell'offerta, decisa dal server
     */
    public Offer(Rfq rfq, Supplier supplier, String currency) {
        this.rfq = Objects.requireNonNull(rfq, "rfq");
        this.supplier = Objects.requireNonNull(supplier, "supplier");
        this.currency = Objects.requireNonNull(currency, "currency");
        this.status = OfferStatus.DRAFT;
    }

    /**
     * Registra una bozza a partire da dati estratti da un documento.
     *
     * <p>La bozza nasce con lo stesso stato della registrazione manuale: la sola differenza è la
     * provenienza, con la chiave di idempotenza che l'ha prodotta. Nessuna conferma automatica:
     * presentare l'offerta resta un atto del buyer.</p>
     *
     * @param rfq richiesta di offerta di appartenenza, già verificata dal service
     * @param supplier fornitore invitato che risponde
     * @param currency valuta dell'offerta, decisa dal server
     * @param intakeReference chiave di idempotenza della chiamata di intake, non vuota
     */
    public static Offer fromIntake(Rfq rfq, Supplier supplier, String currency,
                                   String intakeReference) {
        Offer offer = new Offer(rfq, supplier, currency);
        offer.source = OfferSource.INTAKE;
        offer.intakeReference = Objects.requireNonNull(intakeReference, "intakeReference");
        return offer;
    }

    public Rfq getRfq() {
        return rfq;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public OfferStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public String getNote() {
        return note;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getWithdrawnAt() {
        return withdrawnAt;
    }

    public Instant getSelectedAt() {
        return selectedAt;
    }

    public Instant getRejectedAt() {
        return rejectedAt;
    }

    public OfferSource getSource() {
        return source;
    }

    public String getIntakeReference() {
        return intakeReference;
    }

    /**
     * Verifica che l'offerta sia ancora una bozza.
     *
     * @throws OfferNotEditableException se è già stata presentata o ha già un esito
     */
    public void requireEditable() {
        if (status != OfferStatus.DRAFT) {
            throw new OfferNotEditableException(supplier.getName(), status);
        }
    }

    /** Data di validità dichiarata dal fornitore; {@code null} finché non viene indicata. */
    public void changeValidity(LocalDate validUntil) {
        requireEditable();
        this.validUntil = validUntil;
    }

    /** Nota facoltativa dell'offerta: {@code null} significa che non c'è. */
    public void changeNote(String note) {
        requireEditable();
        this.note = note;
    }

    /**
     * Dice se la validità dichiarata è già passata.
     *
     * @param today data corrente dell'applicazione
     * @return {@code true} se esiste una validità precedente a oggi
     */
    public boolean isExpired(LocalDate today) {
        return validUntil != null && validUntil.isBefore(today);
    }

    /**
     * @param today data corrente dell'applicazione
     * @throws OfferExpiredException se la validità è passata
     */
    public void requireNotExpired(LocalDate today) {
        if (isExpired(today)) {
            throw new OfferExpiredException(supplier.getName(), validUntil);
        }
    }

    /**
     * Passa l'offerta a {@link OfferStatus#SUBMITTED} registrando il momento della presentazione.
     *
     * <p>Controlla ciò che riguarda il documento: validità dichiarata, validità non scaduta e
     * fornitore ancora attivo. La copertura delle righe e lo stato della richiesta di offerta sono
     * verifiche del service, che vede entrambi i documenti.</p>
     *
     * @param today data corrente dell'applicazione, per la scadenza
     * @param now istante della presentazione
     * @throws InvalidStateTransitionException se l'offerta non è in bozza
     * @throws OfferIncompleteException se manca la validità
     * @throws OfferExpiredException se la validità è già passata
     * @throws InactiveSupplierException se il fornitore è stato disattivato nel frattempo
     */
    public void submit(LocalDate today, Instant now) {
        requireTransitionTo(OfferStatus.SUBMITTED);
        if (validUntil == null) {
            throw new OfferIncompleteException("L'offerta del fornitore " + supplier.getName()
                    + " non dichiara una data di validità");
        }
        requireNotExpired(today);
        if (!supplier.isActive()) {
            throw new InactiveSupplierException(supplier.getName(),
                    "non può presentare nuove offerte");
        }
        status = OfferStatus.SUBMITTED;
        submittedAt = now;
    }

    /**
     * Ritira l'offerta, da bozza o da presentata.
     *
     * <p>Il ritiro è l'alternativa alla cancellazione: il documento resta leggibile e dice che il
     * fornitore non mantiene più la sua dichiarazione. L'aggiudicazione è verificata dal service,
     * perché richiede lo stato della richiesta di offerta.</p>
     *
     * @param now istante del ritiro
     * @throws InvalidStateTransitionException se l'offerta ha già un esito
     */
    public void withdraw(Instant now) {
        requireTransitionTo(OfferStatus.WITHDRAWN);
        status = OfferStatus.WITHDRAWN;
        withdrawnAt = now;
    }

    /**
     * Dichiara l'offerta vincitrice.
     *
     * @param now istante della selezione
     * @throws InvalidStateTransitionException se l'offerta non è presentata
     */
    public void select(Instant now) {
        requireTransitionTo(OfferStatus.SELECTED);
        status = OfferStatus.SELECTED;
        selectedAt = now;
    }

    /**
     * Chiude l'offerta senza scelta quando la richiesta viene aggiudicata a un'altra.
     *
     * @param now istante del rifiuto
     * @throws InvalidStateTransitionException se l'offerta non è presentata
     */
    public void reject(Instant now) {
        requireTransitionTo(OfferStatus.REJECTED);
        status = OfferStatus.REJECTED;
        rejectedAt = now;
    }

    /**
     * Verifica che la macchina a stati ammetta il passaggio a {@code target}.
     *
     * @param target stato di destinazione
     * @throws InvalidStateTransitionException se il passaggio non è ammesso
     */
    public void requireTransitionTo(OfferStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStateTransitionException(
                    "l'offerta del fornitore " + supplier.getName(), status, target);
        }
    }
}
