package com.supplierops.user.web;

import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.supplierops.common.pagination.PageRequests;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.user.dto.ChangePasswordRequest;
import com.supplierops.user.dto.CreateUserRequest;
import com.supplierops.user.dto.SessionResponse;
import com.supplierops.user.dto.UpdatePreferencesRequest;
import com.supplierops.user.dto.UpdateProfileRequest;
import com.supplierops.user.dto.UpdateUserRequest;
import com.supplierops.user.dto.UserPreferencesResponse;
import com.supplierops.user.dto.UserResponse;
import com.supplierops.user.service.UserPreferencesService;
import com.supplierops.user.service.UserService;
import com.supplierops.user.service.UserSessionService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Gestione utenti (solo ADMIN) e area personale di qualunque utente autenticato: profilo, cambio
 * password, preferenze e sessioni attive.
 *
 * <p>I path {@code /me} e {@code /me/**} sono protetti dalla regola {@code authenticated()}
 * dichiarata prima della regola ADMIN su {@code /api/v1/users/**}: l'ordine delle regole di
 * sicurezza conta.</p>
 *
 * <p>Le sessioni sono identificate dalla famiglia di refresh token, che arriva dal claim
 * {@code sid} dell'access token: la sessione «corrente» è quella da cui parte la richiesta. Non si
 * espongono mai token né hash.</p>
 *
 * <p>Non esiste reset password da parte dell'admin né cancellazione: la disattivazione
 * ({@code active=false}) è l'unica forma di rimozione, per non perdere lo storico.</p>
 */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Utenti", description = "Gestione utenti riservata agli amministratori e area personale (profilo, password, preferenze, sessioni)")
public class UserController {

    /** Campi su cui è ammesso ordinare: qualunque altro valore produce un 400. */
    private static final Set<String> SORTABLE_PROPERTIES = Set.of("email", "fullName", "createdAt", "active");

    /** Ordinamento applicato quando il client non passa {@code ?sort=}. */
    private static final String DEFAULT_SORT = "email,asc";

    private final UserService userService;
    private final UserPreferencesService preferencesService;
    private final UserSessionService sessionService;

    public UserController(UserService userService, UserPreferencesService preferencesService,
                          UserSessionService sessionService) {
        this.userService = userService;
        this.preferencesService = preferencesService;
        this.sessionService = sessionService;
    }

    @GetMapping
    PageResponse<UserResponse> list(@RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size,
                                    @RequestParam(required = false) String sort,
                                    @RequestParam(required = false) String q) {
        return userService.list(
                PageRequests.from(page, size, sort, DEFAULT_SORT, SORTABLE_PROPERTIES), q);
    }

    @PostMapping
    ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = userService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PatchMapping("/{id}")
    UserResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request,
                        @AuthenticationPrincipal Jwt jwt) {
        return userService.update(id, request, UUID.fromString(jwt.getSubject()));
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(userId(jwt), request);
    }

    /** Modifica del proprio nome: email, ruoli e stato attivo non sono toccabili da qui. */
    @PatchMapping("/me")
    UserResponse updateProfile(@AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(userId(jwt), request);
    }

    @GetMapping("/me/preferences")
    UserPreferencesResponse preferences(@AuthenticationPrincipal Jwt jwt) {
        return preferencesService.get(userId(jwt));
    }

    @PatchMapping("/me/preferences")
    UserPreferencesResponse updatePreferences(@AuthenticationPrincipal Jwt jwt,
                                              @RequestBody UpdatePreferencesRequest request) {
        return preferencesService.update(userId(jwt), request);
    }

    /** Sessioni attive dell'utente autenticato, con la sessione corrente segnalata. */
    @GetMapping("/me/sessions")
    List<SessionResponse> sessions(@AuthenticationPrincipal Jwt jwt) {
        return sessionService.listSessions(userId(jwt), sessionId(jwt));
    }

    /**
     * Revoca una propria sessione. La rotta letterale {@code /others} è più specifica di
     * {@code /{sessionId}} e viene scelta prima: un identificativo {@code others} non arriva mai
     * alla conversione in UUID.
     */
    @DeleteMapping("/me/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeSession(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        sessionService.revokeSession(userId(jwt), sessionId);
    }

    /** Revoca tutte le proprie sessioni tranne quella corrente. */
    @DeleteMapping("/me/sessions/others")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeOtherSessions(@AuthenticationPrincipal Jwt jwt) {
        sessionService.revokeOtherSessions(userId(jwt), sessionId(jwt));
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    /** Sessione della richiesta: la famiglia di refresh token scritta nel claim {@code sid}. */
    private static UUID sessionId(Jwt jwt) {
        String sessionId = jwt.getClaimAsString("sid");
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(sessionId);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
