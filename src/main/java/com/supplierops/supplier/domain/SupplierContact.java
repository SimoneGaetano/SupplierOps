package com.supplierops.supplier.domain;

import java.util.Objects;

import com.supplierops.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Contatto di un fornitore: referente con recapiti e ruolo aziendale.
 *
 * <p>È un dato di recapito, non un fatto storico: non è referenziato da RFQ, offerte o ordini ed
 * è l'unica entity di dominio cancellabile fisicamente. Al più uno per fornitore ha
 * {@code primaryContact = true}; l'invariante è garantita dal service e da un indice unico
 * parziale nel database.</p>
 *
 * <p>Il lato proprietario della relazione è qui ({@link ManyToOne} verso {@link Supplier}): non
 * esiste una collezione di contatti dentro il fornitore, quindi nessuna cascata implicita e
 * nessuna rimozione a sorpresa.</p>
 */
@Entity
@Table(name = "supplier_contact")
public class SupplierContact extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(length = 40)
    private String phone;

    @Column(name = "job_title", length = 100)
    private String jobTitle;

    @Column(name = "primary_contact", nullable = false)
    private boolean primaryContact;

    /** Costruttore richiesto da JPA. */
    protected SupplierContact() {
    }

    /**
     * @param supplier fornitore di appartenenza
     * @param fullName nome e cognome del referente, già ripulito dagli spazi esterni
     * @param email recapito email, obbligatorio
     */
    public SupplierContact(Supplier supplier, String fullName, String email) {
        this.supplier = Objects.requireNonNull(supplier, "supplier");
        this.fullName = Objects.requireNonNull(fullName, "fullName");
        this.email = Objects.requireNonNull(email, "email");
        this.primaryContact = false;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public boolean isPrimaryContact() {
        return primaryContact;
    }

    public void changeFullName(String fullName) {
        this.fullName = Objects.requireNonNull(fullName, "fullName");
    }

    public void changeEmail(String email) {
        this.email = Objects.requireNonNull(email, "email");
    }

    public void changePhone(String phone) {
        this.phone = phone;
    }

    public void changeJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public void setPrimaryContact(boolean primaryContact) {
        this.primaryContact = primaryContact;
    }
}
