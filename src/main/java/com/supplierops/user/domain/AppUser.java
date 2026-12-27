package com.supplierops.user.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

/**
 * Utente dell'applicazione: identità (email unica case-insensitive), credenziale (hash BCrypt),
 * stato di attività e ruoli.
 *
 * <p>I ruoli sono una {@link ElementCollection} di enum su {@code user_roles}: il modello ammette
 * più ruoli per utente anche se in M2 gli endpoint li assegnano esplicitamente. La relazione è
 * EAGER perché ogni autenticazione e ogni risposta utente ha bisogno dei ruoli: un caricamento
 * lazy fuori dalla transazione produrrebbe solo errori.</p>
 *
 * <p>Le colonne di audit sono valorizzate da Spring Data JPA ({@code AuditingEntityListener}):
 * {@code createdBy}/{@code updatedBy} arrivano dall'utente autenticato, quindi restano vuoti
 * quando l'utente nasce dal bootstrap, dove non esiste ancora un attore.</p>
 *
 * <p><strong>Limite noto:</strong> l'entity non ha {@code @Version}. Due modifiche simultanee
 * allo stesso utente seguono il last-write-wins: è un'anagrafica, non un invariante economico come
 * l'approvazione di un ordine. La scelta è dichiarata nella documentazione del progetto.</p>
 */
@Entity
@Table(name = "app_user")
@EntityListeners(AuditingEntityListener.class)
public class AppUser {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 60)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(nullable = false)
    private boolean active;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role", nullable = false, length = 40)
    @Enumerated(EnumType.STRING)
    private Set<UserRole> roles = EnumSet.noneOf(UserRole.class);

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @LastModifiedBy
    @Column(name = "updated_by")
    private UUID updatedBy;

    /** Costruttore richiesto da JPA. */
    protected AppUser() {
    }

    public AppUser(String email, String passwordHash, String fullName, Collection<UserRole> roles) {
        this.email = Objects.requireNonNull(email, "email");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.fullName = Objects.requireNonNull(fullName, "fullName");
        this.roles = toEnumSet(roles);
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean isActive() {
        return active;
    }

    public Set<UserRole> getRoles() {
        return Set.copyOf(roles);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash, "newPasswordHash");
    }

    public void replaceRoles(Collection<UserRole> newRoles) {
        this.roles.clear();
        this.roles.addAll(toEnumSet(newRoles));
    }

    public void setFullName(String fullName) {
        this.fullName = Objects.requireNonNull(fullName, "fullName");
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    private static EnumSet<UserRole> toEnumSet(Collection<UserRole> roles) {
        Objects.requireNonNull(roles, "roles");
        if (roles.isEmpty()) {
            throw new IllegalArgumentException("Un utente deve avere almeno un ruolo");
        }
        return EnumSet.copyOf(roles);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AppUser that)) {
            return false;
        }
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
