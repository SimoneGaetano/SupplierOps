package com.supplierops.user.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Sessione rinnovabile: una riga per login/dispositivo.
 *
 * <p>In database non viene mai salvato il token opaco: solo il suo hash SHA-256
 * ({@code token_hash}, unico). Il valore in chiaro esiste solo nella risposta al client e non
 * viene registrato nei log. La {@code familyId} raggruppa tutte le rotazioni della stessa
 * sessione: revocare la famiglia equivale a chiudere quella sessione.</p>
 *
 * <p>{@code replacedByTokenId} è un UUID scalare e non una relazione JPA: il legame serve solo a
 * ricostruire la catena delle rotazioni, la foreign key resta nel database. {@code userId} è
 * anch'esso scalare per lo stesso motivo (il modulo {@code user} possiede entrambe le tabelle, ma
 * il token non ha bisogno di navigare l'utente).</p>
 *
 * <p>L'id è generato dall'applicazione nel costruttore e non da Hibernate: durante la rotazione il
 * token nuovo deve conoscere il proprio id per registrarlo sul token sostituito, prima che la riga
 * venga inserita. Un identificativo assegnato rende esplicita questa catena.</p>
 */
@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "revoked_reason", length = 32)
    private RefreshTokenRevokedReason revokedReason;

    @Column(name = "replaced_by_token_id")
    private UUID replacedByTokenId;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    /** Etichetta della sessione: lo User-Agent del browser/client che l'ha aperta. */
    @Column(name = "user_agent", length = 255)
    private String userAgent;

    /** Lunghezza della colonna {@code refresh_token.user_agent}. */
    public static final int MAX_USER_AGENT_LENGTH = 255;

    /** Costruttore richiesto da JPA. */
    protected RefreshToken() {
    }

    public RefreshToken(UUID id, UUID userId, String tokenHash, UUID familyId, Instant issuedAt, Instant expiresAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.familyId = Objects.requireNonNull(familyId, "familyId");
        this.issuedAt = Objects.requireNonNull(issuedAt, "issuedAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        if (!expiresAt.isAfter(issuedAt)) {
            throw new IllegalArgumentException("expiresAt deve essere successivo a issuedAt");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public RefreshTokenRevokedReason getRevokedReason() {
        return revokedReason;
    }

    public UUID getReplacedByTokenId() {
        return replacedByTokenId;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpiredAt(Instant instant) {
        return !expiresAt.isAfter(instant);
    }

    /** Revoca il token registrando motivo e, se presente, il sostituto nella catena di rotazione. */
    public void revoke(Instant revokedAt, RefreshTokenRevokedReason reason, UUID replacementTokenId) {
        if (isRevoked()) {
            throw new IllegalStateException("Il refresh token è già revocato");
        }
        this.revokedAt = Objects.requireNonNull(revokedAt, "revokedAt");
        this.revokedReason = Objects.requireNonNull(reason, "reason");
        this.replacedByTokenId = replacementTokenId;
    }

    public void markUsed(Instant usedAt) {
        this.lastUsedAt = Objects.requireNonNull(usedAt, "usedAt");
    }

    /**
     * Registra lo User-Agent del client come etichetta della sessione. Gli spazi esterni vengono
     * rimossi, un valore vuoto lascia la colonna vuota (mai una stringa vuota) e un valore più
     * lungo della colonna viene troncato: uno User-Agent lo sceglie il client e non deve poter far
     * fallire il login.
     */
    public void labelWith(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            this.userAgent = null;
            return;
        }
        String trimmed = userAgent.trim();
        this.userAgent = trimmed.length() > MAX_USER_AGENT_LENGTH
                ? trimmed.substring(0, MAX_USER_AGENT_LENGTH)
                : trimmed;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RefreshToken that)) {
            return false;
        }
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
