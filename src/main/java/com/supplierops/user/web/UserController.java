package com.supplierops.user.web;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
import com.supplierops.user.dto.UpdateUserRequest;
import com.supplierops.user.dto.UserResponse;
import com.supplierops.user.service.UserService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Gestione utenti (solo ADMIN) e cambio della propria password (qualunque utente autenticato).
 *
 * <p>Il path {@code /me/password} è protetto dalla regola {@code authenticated()} dichiarata prima
 * della regola ADMIN su {@code /api/v1/users/**}: l'ordine delle regole di sicurezza conta.</p>
 *
 * <p>Non esiste reset password da parte dell'admin né cancellazione: la disattivazione
 * ({@code active=false}) è l'unica forma di rimozione, per non perdere lo storico.</p>
 */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Utenti", description = "Gestione utenti riservata agli amministratori e cambio della propria password")
public class UserController {

    /** Campi su cui è ammesso ordinare: qualunque altro valore produce un 400. */
    private static final Set<String> SORTABLE_PROPERTIES = Set.of("email", "fullName", "createdAt", "active");

    /** Ordinamento applicato quando il client non passa {@code ?sort=}. */
    private static final String DEFAULT_SORT = "email,asc";

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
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
        userService.changePassword(UUID.fromString(jwt.getSubject()), request);
    }
}
