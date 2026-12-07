package com.supplierops.user.service;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.EmailAlreadyExistsException;
import com.supplierops.common.error.InvalidCurrentPasswordException;
import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.security.SecurityEventLogger;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.PasswordPolicy;
import com.supplierops.user.domain.RefreshTokenRevokedReason;
import com.supplierops.user.domain.UserRole;
import com.supplierops.user.dto.ChangePasswordRequest;
import com.supplierops.user.dto.CreateUserRequest;
import com.supplierops.user.dto.UpdateUserRequest;
import com.supplierops.user.dto.UserResponse;
import com.supplierops.user.repository.AppUserRepository;

/**
 * Casi d'uso sugli utenti: creazione, elenco, modifica di ruoli/attività, cambio password.
 *
 * <p>Il service è il punto in cui vivono le regole (email normalizzata, policy della password,
 * revoca delle sessioni) e i confini transazionali. I controller non conoscono le entity.</p>
 */
@Service
public class UserService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final RefreshTokenService refreshTokenService;
    private final SecurityEventLogger securityEvents;
    private final UserMapper mapper;

    public UserService(AppUserRepository userRepository, PasswordEncoder passwordEncoder,
                       PasswordPolicy passwordPolicy, RefreshTokenService refreshTokenService,
                       SecurityEventLogger securityEvents, UserMapper mapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.refreshTokenService = refreshTokenService;
        this.securityEvents = securityEvents;
        this.mapper = mapper;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistsException(email);
        }
        passwordPolicy.validate(request.password());
        AppUser user = new AppUser(email, passwordEncoder.encode(request.password()),
                request.fullName().trim(), request.roles());
        userRepository.save(user);
        return mapper.toResponse(user);
    }

    /**
     * Primo amministratore, creato dal bootstrap quando il database non ha utenti.
     *
     * <p>Non passa dai controlli di autorizzazione: il bootstrap gira prima che esista una richiesta
     * HTTP. La password viene comunque validata e hashata; {@code created_by} resta null.</p>
     */
    @Transactional
    public AppUser createBootstrapAdmin(String email, String rawPassword) {
        passwordPolicy.validate(rawPassword);
        AppUser admin = new AppUser(normalizeEmail(email), passwordEncoder.encode(rawPassword),
                "Amministratore", Set.of(UserRole.ADMIN));
        return userRepository.save(admin);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Pageable pageable) {
        return PageResponse.of(userRepository.findAll(pageable).map(mapper::toResponse));
    }

    @Transactional
    public UserResponse update(UUID userId, UpdateUserRequest request) {
        AppUser user = getById(userId);
        if (request.roles() != null) {
            if (request.roles().isEmpty()) {
                throw new InvalidRequestException("roles", "Assegnare almeno un ruolo");
            }
            user.replaceRoles(request.roles());
        }
        if (request.active() != null) {
            boolean wasActive = user.isActive();
            user.setActive(request.active());
            if (wasActive && !request.active()) {
                refreshTokenService.revokeAllForUser(userId, RefreshTokenRevokedReason.USER_DISABLED);
                securityEvents.userDeactivated(userId);
            }
        }
        userRepository.save(user);
        return mapper.toResponse(user);
    }

    /**
     * Cambio della propria password.
     *
     * <p>La password attuale viene verificata prima di qualsiasi modifica: se è errata non si
     * revoca nulla. Se è corretta, tutte le famiglie di refresh token vengono revocate nella stessa
     * transazione: gli access token già emessi restano validi fino a scadenza (≤ 15 minuti), ma
     * nessuna sessione può più essere rinnovata.</p>
     */
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        AppUser user = getById(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidCurrentPasswordException();
        }
        passwordPolicy.validate(request.newPassword());
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(userId, RefreshTokenRevokedReason.PASSWORD_CHANGED);
        securityEvents.passwordChanged(userId);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrent(UUID userId) {
        return mapper.toResponse(getById(userId));
    }

    @Transactional(readOnly = true)
    public AppUser getById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utente non trovato"));
    }

    /** Email salvata in minuscolo: il vincolo unico è su {@code lower(email)}. */
    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

