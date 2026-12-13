package com.supplierops.user.web;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.user.dto.LoginRequest;
import com.supplierops.user.dto.RefreshTokenRequest;
import com.supplierops.user.dto.TokenResponse;
import com.supplierops.user.dto.UserResponse;
import com.supplierops.user.service.AuthService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Endpoint di autenticazione.
 *
 * <p>Login e refresh sono pubblici; {@code /me} richiede un access token valido. Il controller è
 * sottile: valida il formato dell'input e delega al service, che applica le regole.</p>
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticazione", description = "Login, rinnovo, logout e profilo dell'utente corrente")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request.refreshToken());
    }

    /** 204 anche per un token sconosciuto: il logout non è un oracolo sulla validità dei token. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
    }

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.currentUser(UUID.fromString(jwt.getSubject()));
    }
}
