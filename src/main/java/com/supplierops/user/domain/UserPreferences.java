package com.supplierops.user.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Preferenze persistite di un utente: tema, barra laterale e righe per pagina di default.
 *
 * <p>Una riga per utente ({@code user_id} univoco): le preferenze sono un'estensione ortogonale
 * dell'anagrafica e stanno in una tabella propria invece di aggiungere colonne a
 * {@code app_user}. Gli utenti preesistenti senza riga ricevono i valori di default in lettura; la
 * prima modifica crea la riga (upsert).</p>
 *
 * <p>L'id è generato nel costruttore: la riga nasce solo quando l'utente salva una preferenza e
 * non serve alcun generatore di Hibernate.</p>
 */
@Entity
@Table(name = "user_preferences")
@EntityListeners(AuditingEntityListener.class)
public class UserPreferences {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserTheme theme;

    @Column(name = "sidebar_collapsed", nullable = false)
    private boolean sidebarCollapsed;

    @Column(name = "default_page_size", nullable = false)
    private int defaultPageSize;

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
    protected UserPreferences() {
    }

    public UserPreferences(UUID userId, UserTheme theme, boolean sidebarCollapsed, int defaultPageSize) {
        this.id = UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId");
        this.theme = Objects.requireNonNull(theme, "theme");
        this.sidebarCollapsed = sidebarCollapsed;
        this.defaultPageSize = defaultPageSize;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UserTheme getTheme() {
        return theme;
    }

    public boolean isSidebarCollapsed() {
        return sidebarCollapsed;
    }

    public int getDefaultPageSize() {
        return defaultPageSize;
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

    public void setTheme(UserTheme theme) {
        this.theme = Objects.requireNonNull(theme, "theme");
    }

    public void setSidebarCollapsed(boolean sidebarCollapsed) {
        this.sidebarCollapsed = sidebarCollapsed;
    }

    public void setDefaultPageSize(int defaultPageSize) {
        this.defaultPageSize = defaultPageSize;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserPreferences that)) {
            return false;
        }
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
