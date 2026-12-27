package com.supplierops.user.service;

import java.util.List;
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
import com.supplierops.common.error.LastAdminProtectedException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.error.SelfDeactivationForbiddenException;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.search.SearchTerm;
import com.supplierops.common.security.SecurityEventLogger;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.PasswordPolicy;
import com.supplierops.user.domain.RefreshTokenRevokedReason;
import com.supplierops.user.domain.UserRole;
import com.supplierops.user.dto.ChangePasswordRequest;
import com.supplierops.user.dto.CreateUserRequest;
import com.supplierops.user.dto.UpdateUserRequest;
import com.supplierops.user.dto.UpdateProfileRequest;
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

    /**
     * Elenco paginato: {@code q} cerca su email e nome, senza distinzione di maiuscole e con i
     * caratteri jolly trattati come testo; senza {@code q} l'elenco è completo.
     */
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Pageable pageable, String q) {
        return PageResponse.of(userRepository.search(SearchTerm.like(q), pageable)
                .map(mapper::toResponse));
    }

    /**
     * Modifica di ruoli e stato di attività di un utente.
     *
     * <p>Due regole proteggono l'amministrazione del sistema:</p>
     * <ul>
     *   <li>un amministratore non può <strong>disattivare se stesso</strong>: perderebbe l'accesso
     *       senza un modo per rientrare;</li>
     *   <li>nessuna operazione — disattivazione o rimozione del ruolo {@code ADMIN} — può lasciare
     *       il sistema <strong>senza amministratori attivi</strong>: nessuno potrebbe più gestire
     *       utenti, ruoli e accessi.</li>
     * </ul>
     *
     * <p>La prima regola ha la precedenza: è più specifica e vale anche quando l'amministratore è
     * l'ultimo rimasto. La seconda richiede di leggere un conteggio e di decidere una scrittura in
     * base a quel conteggio: due disattivazioni simultanee degli ultimi due amministratori
     * leggerebbero entrambe «due amministratori» e procederebbero. Per questo, quando la modifica
     * può togliere un amministratore attivo, le righe degli amministratori attivi vengono bloccate
     * prima di essere lette: la seconda transazione attende il commit della prima e conta lo stato
     * aggiornato. L'entità {@code app_user} resta senza {@code @Version}: il lock pessimistico
     * serve qui, dove il conteggio è parte dell'invariante, non per le modifiche anagrafiche.</p>
     */
    @Transactional
    public UserResponse update(UUID userId, UpdateUserRequest request, UUID actorId) {
        if (Boolean.FALSE.equals(request.active()) && userId.equals(actorId)) {
            throw new SelfDeactivationForbiddenException();
        }
        if (request.roles() != null && request.roles().isEmpty()) {
            throw new InvalidRequestException("roles", "Assegnare almeno un ruolo");
        }

        boolean mayRemoveActiveAdmin =
                request.roles() != null || Boolean.FALSE.equals(request.active());
        List<AppUser> activeAdmins = mayRemoveActiveAdmin
                ? userRepository.lockActiveAdmins(UserRole.ADMIN)
                : List.of();

        AppUser user = getById(userId);
        boolean staysActiveAdmin = resultingActive(user, request)
                && resultingRoles(user, request).contains(UserRole.ADMIN);
        boolean anotherActiveAdminExists = activeAdmins.stream()
                .anyMatch(admin -> !admin.getId().equals(userId));
        if (isActiveAdmin(user) && !staysActiveAdmin && !anotherActiveAdminExists) {
            throw new LastAdminProtectedException();
        }

        if (request.roles() != null) {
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

    /** L'utente è un amministratore con l'account attivo. */
    private static boolean isActiveAdmin(AppUser user) {
        return user.isActive() && user.getRoles().contains(UserRole.ADMIN);
    }

    /** Stato di attività che l'utente avrà dopo la modifica richiesta. */
    private static boolean resultingActive(AppUser user, UpdateUserRequest request) {
        return request.active() != null ? request.active() : user.isActive();
    }

    /** Ruoli che l'utente avrà dopo la modifica richiesta: {@code roles} sostituisce l'insieme. */
    private static Set<UserRole> resultingRoles(AppUser user, UpdateUserRequest request) {
        return request.roles() != null ? Set.copyOf(request.roles()) : user.getRoles();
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

    /**
     * Modifica del proprio profilo: solo il nome completo. Email, ruoli e stato di attivazione
     * restano di competenza dell'amministratore (o del bootstrap) e non sono toccati: la richiesta
     * non li contiene proprio. Il nome viene ripulito dagli spazi esterni.
     */
    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        AppUser user = getById(userId);
        user.setFullName(request.fullName().trim());
        userRepository.save(user);
        return mapper.toResponse(user);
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

