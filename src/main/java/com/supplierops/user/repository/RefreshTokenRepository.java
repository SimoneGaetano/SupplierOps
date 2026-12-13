package com.supplierops.user.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.user.domain.RefreshToken;
import com.supplierops.user.domain.RefreshTokenRevokedReason;

import jakarta.persistence.LockModeType;

/**
 * Persistenza dei refresh token.
 *
 * <p>La ricerca per hash usa un {@code SELECT ... FOR UPDATE}: due refresh simultanei con lo
 * stesso token vengono serializzati, quindi solo uno può ruotarlo e l'altro finisce nella
 * reuse detection invece di creare due rami della stessa famiglia.</p>
 *
 * <p>Le revoche di famiglia e per utente sono {@code UPDATE} in massa: evitano di caricare tutte
 * le righe quando non serve e sono atomiche nella transazione chiamante.</p>
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RefreshToken t where t.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken t
               set t.revokedAt = :revokedAt, t.revokedReason = :reason
             where t.familyId = :familyId and t.revokedAt is null
            """)
    int revokeFamily(@Param("familyId") UUID familyId,
                     @Param("reason") RefreshTokenRevokedReason reason,
                     @Param("revokedAt") Instant revokedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken t
               set t.revokedAt = :revokedAt, t.revokedReason = :reason
             where t.userId = :userId and t.revokedAt is null
            """)
    int revokeAllForUser(@Param("userId") UUID userId,
                         @Param("reason") RefreshTokenRevokedReason reason,
                         @Param("revokedAt") Instant revokedAt);

    /**
     * Cancella i token non più validi da oltre la soglia indicata. Un token valido (non scaduto,
     * non revocato) non soddisfa nessuna delle due condizioni e resta in database.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from RefreshToken t
             where t.expiresAt < :cutoff
                or (t.revokedAt is not null and t.revokedAt < :cutoff)
            """)
    int deleteStaleTokens(@Param("cutoff") Instant cutoff);
}
