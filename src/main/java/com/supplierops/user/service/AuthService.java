package com.supplierops.user.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.supplierops.common.error.InvalidCredentialsException;
import com.supplierops.common.error.InvalidRefreshTokenException;
import com.supplierops.common.security.AccessTokenService;
import com.supplierops.common.security.SecurityEventLogger;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.RefreshTokenRevokedReason;
import com.supplierops.user.domain.UserRole;
import com.supplierops.user.dto.LoginRequest;
import com.supplierops.user.dto.TokenResponse;
import com.supplierops.user.dto.UserResponse;
import com.supplierops.user.repository.AppUserRepository;
import com.supplierops.user.service.RefreshTokenService.IssuedRefreshToken;
import com.supplierops.user.service.RefreshTokenService.RotatedRefreshToken;

/**
 * Autenticazione: login, refresh, logout e utente corrente.
 *
 * <p>Orchestrazione volutamente <strong>non</strong> transazionale: ogni operazione che scrive
 * (emissione e rotazione dei refresh token, revoca) è transazionale nel servizio dedicato. Così la
 * reuse detection può committare la revoca della famiglia e solo dopo produrre un 401, senza che
 * l'eccezione faccia rollback della revoca stessa.</p>
 *
 * <p>Il login non distingue email inesistente, password errata e utente disattivato: stesso 401 e
 * stesso tempo di risposta, calcolato eseguendo comunque un confronto BCrypt quando l'utente non
 * esiste.</p>
 */
@Service
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;
    private final UserService userService;
    private final SecurityEventLogger securityEvents;
    private final Clock clock;
    private final String dummyPasswordHash;

    public AuthService(AppUserRepository userRepository, PasswordEncoder passwordEncoder,
                       AccessTokenService accessTokenService, RefreshTokenService refreshTokenService,
                       UserService userService, SecurityEventLogger securityEvents, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
        this.userService = userService;
        this.securityEvents = securityEvents;
        this.clock = clock;
        // Hash di comodo per equalizzare il costo del login quando l'email non esiste.
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public TokenResponse login(LoginRequest request, String userAgent) {
        String email = request.email().trim();
        Optional<AppUser> found = userRepository.findByEmailIgnoreCase(email);
        boolean credentialsMatch = found
                .map(user -> passwordEncoder.matches(request.password(), user.getPasswordHash()))
                .orElseGet(() -> passwordEncoder.matches(request.password(), dummyPasswordHash));
        if (found.isEmpty() || !credentialsMatch || !found.get().isActive()) {
            securityEvents.loginFailed(email);
            throw new InvalidCredentialsException();
        }
        return issueTokens(found.get(), UUID.randomUUID(), userAgent);
    }

    public TokenResponse refresh(String rawToken, String userAgent) {
        RotatedRefreshToken rotated = refreshTokenService.rotate(rawToken, userAgent)
                .orElseThrow(InvalidRefreshTokenException::new);
        Optional<AppUser> user = userRepository.findById(rotated.userId());
        if (user.isEmpty() || !user.get().isActive()) {
            refreshTokenService.revokeFamily(rotated.userId(), rotated.familyId(),
                    RefreshTokenRevokedReason.USER_DISABLED);
            throw new InvalidRefreshTokenException();
        }
        String accessToken = accessTokenService.createAccessToken(user.get().getId(), roleNames(user.get()),
                rotated.familyId());
        return new TokenResponse(accessToken, TOKEN_TYPE, accessTokenService.accessTokenTtlSeconds(),
                rotated.rawToken(), secondsUntil(rotated.expiresAt()));
    }

    /** Il logout è idempotente: un token sconosciuto o già revocato produce comunque 204. */
    public void logout(String rawToken) {
        refreshTokenService.revokeFamilyByToken(rawToken);
    }

    public UserResponse currentUser(UUID userId) {
        return userService.getCurrent(userId);
    }

    private TokenResponse issueTokens(AppUser user, UUID familyId, String userAgent) {
        String accessToken = accessTokenService.createAccessToken(user.getId(), roleNames(user), familyId);
        IssuedRefreshToken refreshToken = refreshTokenService.issue(user.getId(), familyId, userAgent);
        return new TokenResponse(accessToken, TOKEN_TYPE, accessTokenService.accessTokenTtlSeconds(),
                refreshToken.rawToken(), secondsUntil(refreshToken.expiresAt()));
    }

    private List<String> roleNames(AppUser user) {
        return user.getRoles().stream().map(UserRole::name).toList();
    }

    private long secondsUntil(Instant expiresAt) {
        return Math.max(0, Duration.between(clock.instant(), expiresAt).toSeconds());
    }
}
