package cl.milsabores.api.controller;

import cl.milsabores.api.dto.ApiDtos.AuthResponse;
import cl.milsabores.api.dto.ApiDtos.LoginRequest;
import cl.milsabores.api.dto.ApiDtos.RegisterRequest;
import cl.milsabores.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Inicio de sesión y gestión de tokens")
public class AuthController {
    private final AuthService auth;
    private final boolean refreshCookieSecure;
    private final Duration refreshTokenTtl;

    public AuthController(
        AuthService auth,
        @Value("${app.security.refresh-cookie-secure:true}") boolean refreshCookieSecure,
        @Value("${app.security.jwt.refresh-ttl:P7D}") Duration refreshTokenTtl
    ) {
        this.auth = auth;
        this.refreshCookieSecure = refreshCookieSecure;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica un usuario y emite tokens", security = {})
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        try {
            return tokenResponse(auth.login(request));
        } catch (AuthService.InvalidCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas.");
        }
    }

    @PostMapping("/register")
    @Operation(summary = "Registra un cliente y crea su sesión", security = {})
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        try {
            return tokenResponse(auth.register(request));
        } catch (AuthService.AccountAlreadyExistsException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El RUN o correo ya está registrado.");
        }
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rota el refresh token y emite un nuevo access token", security = {})
    public ResponseEntity<AuthResponse> refresh(
        @CookieValue(name = "refresh_token", required = false) String refreshToken
    ) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido o expirado.");
        }
        AuthService.IssuedSession session = auth.refresh(refreshToken)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido o expirado."));
        return tokenResponse(session);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoca la sesión asociada al refresh token", security = {})
    public ResponseEntity<Void> logout(
        @CookieValue(name = "refresh_token", required = false) String refreshToken
    ) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            auth.logout(refreshToken);
        }
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
            .build();
    }

    private ResponseEntity<AuthResponse> tokenResponse(AuthService.IssuedSession session) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header("Pragma", "no-cache")
            .header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken(), refreshTokenTtl).toString())
            .body(session.response());
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from("refresh_token", value)
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Strict")
            .path("/api/auth")
            .maxAge(maxAge)
            .build();
    }
}
