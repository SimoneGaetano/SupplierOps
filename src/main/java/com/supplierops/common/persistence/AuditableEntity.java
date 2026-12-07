package com.supplierops.common.persistence;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/**
 * Base delle entity di dominio: identificativo UUID e colonne di audit comuni.
 *
 * <p>L'identificativo è generato dall'applicazione, quindi non è mai un numero sequenziale
 * esposto e indovinabile. Le quattro colonne di audit sono valorizzate da Spring Data JPA
 * ({@link AuditingEntityListener}): le date arrivano dall'orologio dell'applicazione, gli utenti
 * dal {@code sub} del token autenticato. Senza un attore — per esempio i dati preparati dai test o
 * un utente creato dal bootstrap — restano {@code null}: è il motivo per cui le colonne
 * {@code created_by}/{@code updated_by} sono nullabili anche nel database.</p>
 *
 * <p>L'uguaglianza è basata sull'identificativo, come nelle altre entity del progetto: due
 * istanze che rappresentano la stessa riga sono uguali. Prima del salvataggio l'id è nullo, quindi
 * due entity non ancora persistite restano diverse.</p>
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditableEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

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
    protected AuditableEntity() {
    }

    public UUID getId() {
        return id;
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

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        UUID otherId = ((AuditableEntity) other).id;
        return id != null && id.equals(otherId);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }
}
