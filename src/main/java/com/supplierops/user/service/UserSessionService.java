package com.supplierops.user.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.user.domain.RefreshToken;
import com.supplierops.user.domain.RefreshTokenRevokedReason;
import com.supplierops.user.dto.SessionResponse;
import com.supplierops.user.repository.RefreshTokenRepository;

/**
 * Sessioni attive dell'utente autenticato, lette sulla tabella dei refresh token.
 *
 * <p>Ogni login apre una famiglia di refresh token: la famiglia <strong>è</strong> la sessione
 * (un dispositivo/browser). La rotazione del refresh sostituisce il token dentro la stessa
 * famiglia e conserva la scadenza, quindi in ogni famiglia attiva esiste una sola riga non
 * revocata e non scaduta: quella è la sessione da mostrare. L'identificativo esposto è la
 * famiglia, stabile fra i rinnovi; il token e il suo hash non escono mai dal modulo.</p>
 *
 * <p>La sessione «corrente» arriva dal claim {@code sid} dell'access token, cioè la famiglia del
 * refresh token con cui il token è stato emesso: il cookie del refresh ha percorso
 * {@code /api/v1/auth/web} e non accompagna le chiamate agli altri endpoint.</p>
 */
@Service
public class UserSessionService {

    private final RefreshTokenRepository repository;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    public UserSessionService(RefreshTokenRepository repository, RefreshTokenService refreshTokenService,
                              Clock clock) {
        this.repository = repository;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
    }

    /**
     * Sessioni attive dell'utente (non revocate e non scadute), dalla più usata di recente.
     * {@code currentSessionId} è la famiglia della sessione da cui arriva la richiesta, se nota.
     */
    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(UUID userId, UUID currentSessionId) {
        Instant now = clock.instant();
        Map<UUID, List<RefreshToken>> byFamily = new LinkedHashMap<>();
        for (RefreshToken token : repository.findByUserIdOrderByIssuedAtDesc(userId)) {
            byFamily.computeIfAbsent(token.getFamilyId(), key -> new ArrayList<>()).add(token);
        }
        List<SessionResponse> sessions = new ArrayList<>();
        for (Map.Entry<UUID, List<RefreshToken>> entry : byFamily.entrySet()) {
            List<RefreshToken> tokens = entry.getValue();
            Optional<RefreshToken> active = tokens.stream()
                    .filter(token -> !token.isRevoked() && !token.isExpiredAt(now))
                    .findFirst();
            if (active.isEmpty()) {
                continue;
            }
            RefreshToken current = active.get();
            Instant createdAt = tokens.stream()
                    .map(RefreshToken::getIssuedAt)
                    .min(Comparator.naturalOrder())
                    .orElse(current.getIssuedAt());
            Instant lastUsedAt = current.getLastUsedAt() != null ? current.getLastUsedAt() : current.getIssuedAt();
            sessions.add(new SessionResponse(entry.getKey(), userAgentOf(tokens, current), createdAt,
                    lastUsedAt, current.getExpiresAt(), entry.getKey().equals(currentSessionId)));
        }
        sessions.sort(Comparator.comparing(SessionResponse::lastUsedAt).reversed()
                .thenComparing(Comparator.comparing(SessionResponse::createdAt).reversed()));
        return sessions;
    }

    /**
     * Revoca una sessione dell'utente. Una sessione di un altro utente non esiste per chi chiede:
     * la ricerca è filtrata su {@code user_id} e il risultato è un {@code 404}, non un {@code 403}.
     */
    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        if (repository.findByFamilyIdAndUserId(sessionId, userId).isEmpty()) {
            throw new ResourceNotFoundException("Sessione non trovata");
        }
        refreshTokenService.revokeFamily(userId, sessionId, RefreshTokenRevokedReason.REVOKED);
    }

    /**
     * Revoca tutte le sessioni attive tranne quella corrente. Senza una sessione corrente nota
     * (per esempio un client che usa solo l'access token) vengono revocate tutte.
     *
     * @return numero di famiglie revocate
     */
    @Transactional
    public int revokeOtherSessions(UUID userId, UUID currentSessionId) {
        Instant now = clock.instant();
        Set<UUID> otherFamilies = new LinkedHashSet<>();
        for (RefreshToken token : repository.findByUserIdOrderByIssuedAtDesc(userId)) {
            if (!token.isRevoked() && !token.isExpiredAt(now) && !token.getFamilyId().equals(currentSessionId)) {
                otherFamilies.add(token.getFamilyId());
            }
        }
        int revoked = 0;
        for (UUID familyId : otherFamilies) {
            revoked += refreshTokenService.revokeFamily(userId, familyId, RefreshTokenRevokedReason.REVOKED);
        }
        return revoked;
    }

    /** L'etichetta della sessione: quella del token attivo, altrimenti la più recente non vuota. */
    private static String userAgentOf(List<RefreshToken> tokens, RefreshToken active) {
        if (active.getUserAgent() != null) {
            return active.getUserAgent();
        }
        return tokens.stream()
                .map(RefreshToken::getUserAgent)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse(null);
    }
}
