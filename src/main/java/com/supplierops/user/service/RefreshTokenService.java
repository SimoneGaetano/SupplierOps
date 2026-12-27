package com.supplierops.user.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.security.RefreshTokenGenerator;
import com.supplierops.common.security.SecurityEventLogger;
import com.supplierops.common.security.SecurityProperties;
import com.supplierops.user.domain.RefreshToken;
import com.supplierops.user.domain.RefreshTokenRevokedReason;
import com.supplierops.user.repository.RefreshTokenRepository;

/**
 * Ciclo di vita dei refresh token: emissione, rotazione, revoca.
 *
 * <p>Regole implementate:</p>
 * <ul>
 *   <li>il token in chiaro esiste solo nella risposta; in database va l'hash SHA-256;</li>
 *   <li>ogni refresh ruota il token: quello presentato viene revocato con
 *       {@link RefreshTokenRevokedReason#ROTATED} e collegato al sostituto;</li>
 *   <li>un token già revocato presentato di nuovo è reuse detection: si revoca l'intera famiglia
 *       e si risponde 401. La revoca deve essere <strong>committata</strong>: per questo
 *       {@link #rotate(String)} restituisce un {@code Optional.empty()} invece di lanciare, e la
 *       decisione HTTP viene presa dal chiamante fuori da questa transazione;</li>
 *   <li>la nuova scadenza coincide con quella del token presentato: la finestra assoluta della
 *       famiglia non si estende con i rinnovi.</li>
 * </ul>
 */
@Service
public class RefreshTokenService {

    /**
     * Un token scaduto o revocato resta in database trenta giorni: è il margine per ricostruire una
     * sessione durante una verifica, poi è solo un dato di sicurezza inutile.
     */
    public static final Duration STALE_RETENTION = Duration.ofDays(30);

    private final RefreshTokenRepository repository;
    private final RefreshTokenGenerator generator;
    private final SecurityProperties properties;
    private final SecurityEventLogger securityEvents;
    private final Clock clock;

    public RefreshTokenService(RefreshTokenRepository repository, RefreshTokenGenerator generator,
                               SecurityProperties properties, SecurityEventLogger securityEvents, Clock clock) {
        this.repository = repository;
        this.generator = generator;
        this.properties = properties;
        this.securityEvents = securityEvents;
        this.clock = clock;
    }

    /**
     * Primo token di una sessione (login). La famiglia identifica la sessione stessa; lo
     * User-Agent del client diventa l'etichetta della sessione e l'emissione conta come primo uso.
     */
    @Transactional
    public IssuedRefreshToken issue(UUID userId, UUID familyId, String userAgent) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.refreshTokenTtl());
        String rawToken = generator.generate();
        RefreshToken token = new RefreshToken(UUID.randomUUID(), userId, generator.hash(rawToken),
                familyId, now, expiresAt);
        token.labelWith(userAgent);
        token.markUsed(now);
        repository.save(token);
        return new IssuedRefreshToken(rawToken, familyId, expiresAt);
    }

    /**
     * Ruota il token presentato. Restituisce vuoto per qualunque token non utilizzabile
     * (inesistente, scaduto, revocato): il chiamante risponde sempre 401 con lo stesso codice.
     *
     * <p>Il sostituto nasce nella stessa famiglia e con la stessa scadenza del token presentato;
     * ne eredita l'etichetta ({@code userAgent}) e, se il client ne manda una nuova, la aggiorna.
     * {@code last_used_at} del sostituto è l'istante del rinnovo: è il token attivo della
     * sessione, quindi è lui a dire quando la sessione è stata usata l'ultima volta.</p>
     */
    @Transactional
    public Optional<RotatedRefreshToken> rotate(String rawToken, String userAgent) {
        Instant now = clock.instant();
        Optional<RefreshToken> found = repository.findByTokenHashForUpdate(generator.hash(rawToken));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        RefreshToken current = found.get();
        if (current.isRevoked()) {
            int revoked = repository.revokeFamily(current.getFamilyId(),
                    RefreshTokenRevokedReason.REUSE_DETECTED, now);
            securityEvents.refreshTokenReuseDetected(current.getUserId(), current.getFamilyId());
            if (revoked > 0) {
                securityEvents.refreshTokenFamilyRevoked(current.getUserId(), current.getFamilyId(),
                        RefreshTokenRevokedReason.REUSE_DETECTED.name());
            }
            return Optional.empty();
        }
        if (current.isExpiredAt(now)) {
            return Optional.empty();
        }

        current.markUsed(now);
        String rawReplacement = generator.generate();
        RefreshToken replacement = new RefreshToken(UUID.randomUUID(), current.getUserId(),
                generator.hash(rawReplacement), current.getFamilyId(), now, current.getExpiresAt());
        replacement.labelWith(userAgent == null || userAgent.isBlank() ? current.getUserAgent() : userAgent);
        replacement.markUsed(now);
        repository.save(replacement);
        current.revoke(now, RefreshTokenRevokedReason.ROTATED, replacement.getId());
        return Optional.of(new RotatedRefreshToken(rawReplacement, current.getUserId(),
                current.getFamilyId(), current.getExpiresAt()));
    }

    /** Logout: revoca la famiglia del token presentato. Token sconosciuto o già revocato: nessun errore. */
    @Transactional
    public boolean revokeFamilyByToken(String rawToken) {
        Instant now = clock.instant();
        Optional<RefreshToken> found = repository.findByTokenHash(generator.hash(rawToken));
        if (found.isEmpty()) {
            return false;
        }
        RefreshToken token = found.get();
        int revoked = repository.revokeFamily(token.getFamilyId(), RefreshTokenRevokedReason.LOGOUT, now);
        if (revoked > 0) {
            securityEvents.refreshTokenFamilyRevoked(token.getUserId(), token.getFamilyId(),
                    RefreshTokenRevokedReason.LOGOUT.name());
        }
        return revoked > 0;
    }

    /** Revoca una singola famiglia (es. utente disattivato durante un refresh). */
    @Transactional
    public int revokeFamily(UUID userId, UUID familyId, RefreshTokenRevokedReason reason) {
        int revoked = repository.revokeFamily(familyId, reason, clock.instant());
        if (revoked > 0) {
            securityEvents.refreshTokenFamilyRevoked(userId, familyId, reason.name());
        }
        return revoked;
    }

    /** Revoca tutte le famiglie dell'utente: cambio password o disattivazione. */
    @Transactional
    public int revokeAllForUser(UUID userId, RefreshTokenRevokedReason reason) {
        int revoked = repository.revokeAllForUser(userId, reason, clock.instant());
        if (revoked > 0) {
            securityEvents.allRefreshTokensRevoked(userId, reason.name());
        }
        return revoked;
    }

    /**
     * Elimina i token scaduti o revocati da più di {@link #STALE_RETENTION}.
     *
     * <p>È l'unica cancellazione fisica ammessa nel progetto: riguarda dati di sicurezza, non
     * documenti di business. Il metodo è transazionale e restituisce il numero di righe rimosse; il
     * job giornaliero lo chiama, i test lo chiamano direttamente senza aspettare la schedulazione.</p>
     */
    @Transactional
    public int purgeStaleTokens() {
        return repository.deleteStaleTokens(clock.instant().minus(STALE_RETENTION));
    }

    /** Esito dell'emissione iniziale: token in chiaro, famiglia e scadenza assoluta. */
    public record IssuedRefreshToken(String rawToken, UUID familyId, Instant expiresAt) {
    }

    /** Esito di una rotazione riuscita. */
    public record RotatedRefreshToken(String rawToken, UUID userId, UUID familyId, Instant expiresAt) {
    }
}
