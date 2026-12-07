package com.supplierops.supplier.domain;

import java.util.Objects;

import com.supplierops.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Fornitore: anagrafica con contatti e stato di attività.
 *
 * <p>Non è un utente del sistema. Si identifica con {@code name} più {@code vatNumber}, che è
 * <strong>obbligatorio e unico</strong> sul valore normalizzato. Non si cancella: si disattiva con
 * {@code active = false} e resta leggibile, perché i documenti futuri lo referenzieranno.</p>
 *
 * <p>I contatti non sono una collezione dentro questa entity: {@link SupplierContact} ha una
 * relazione unidirezionale verso il fornitore, quindi si creano, modificano e cancellano senza
 * caricare l'intero fornitore e senza dipendere da cascate.</p>
 */
@Entity
@Table(name = "supplier")
public class Supplier extends AuditableEntity {

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "vat_number", nullable = false, length = 32)
    private String vatNumber;

    @Column(length = 320)
    private String email;

    @Column(length = 40)
    private String phone;

    @Column(name = "address_line", length = 200)
    private String addressLine;

    @Column(length = 100)
    private String city;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Column(nullable = false)
    private boolean active;

    /** Costruttore richiesto da JPA. */
    protected Supplier() {
    }

    /**
     * @param name ragione sociale, già ripulita dagli spazi esterni
     * @param vatNumber partita IVA <strong>normalizzata</strong> (spazi rimossi, maiuscolo)
     * @param countryCode codice paese ISO 3166-1 alpha-2 in maiuscolo
     */
    public Supplier(String name, String vatNumber, String countryCode) {
        this.name = Objects.requireNonNull(name, "name");
        this.vatNumber = Objects.requireNonNull(vatNumber, "vatNumber");
        this.countryCode = Objects.requireNonNull(countryCode, "countryCode");
        this.active = true;
    }

    public String getName() {
        return name;
    }

    public String getVatNumber() {
        return vatNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public String getCity() {
        return city;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public boolean isActive() {
        return active;
    }

    public void rename(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public void changeVatNumber(String vatNumber) {
        this.vatNumber = Objects.requireNonNull(vatNumber, "vatNumber");
    }

    public void changeCountryCode(String countryCode) {
        this.countryCode = Objects.requireNonNull(countryCode, "countryCode");
    }

    public void changeEmail(String email) {
        this.email = email;
    }

    public void changePhone(String phone) {
        this.phone = phone;
    }

    public void changeAddressLine(String addressLine) {
        this.addressLine = addressLine;
    }

    public void changeCity(String city) {
        this.city = city;
    }

    public void changePostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
