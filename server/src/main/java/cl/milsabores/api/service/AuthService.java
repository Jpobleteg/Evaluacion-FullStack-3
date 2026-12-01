package cl.milsabores.api.service;

import cl.milsabores.api.dto.ApiDtos.AuthResponse;
import cl.milsabores.api.dto.ApiDtos.AuthenticatedUser;
import cl.milsabores.api.dto.ApiDtos.LoginRequest;
import cl.milsabores.api.dto.ApiDtos.RegisterRequest;
import cl.milsabores.api.model.RefreshToken;
import cl.milsabores.api.model.UserAccount;
import cl.milsabores.api.model.UserRole;
import cl.milsabores.api.repository.RefreshTokenRepository;
import cl.milsabores.api.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {
    private static final int REFRESH_TOKEN_BYTES = 32;

    private final AuthenticationManager authenticationManager;
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final JwtTokenService jwtTokens;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final Duration refreshTokenTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
        AuthenticationManager authenticationManager,
        UserRepository users,
        RefreshTokenRepository refreshTokens,
        JwtTokenService jwtTokens,
        PasswordEncoder passwordEncoder,
        Clock clock,
        @Value("${app.security.jwt.refresh-ttl:P7D}") Duration refreshTokenTtl
    ) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.jwtTokens = jwtTokens;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.refreshTokenTtl = refreshTokenTtl;
        if (refreshTokenTtl.isZero() || refreshTokenTtl.isNegative()) {
            throw new IllegalArgumentException("The refresh token lifetime must be positive.");
        }
    }

    @Transactional
    public IssuedSession login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        try {
            authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, request.password())
            );
        } catch (AuthenticationException exception) {
            throw new InvalidCredentialsException();
        }

        UserAccount user = users.findByEmailIgnoreCase(email).orElseThrow(InvalidCredentialsException::new);
        return createSession(user, UUID.randomUUID(), clock.instant());
    }

    @Transactional
    public IssuedSession register(RegisterRequest request) {
        String run = request.run().trim().toUpperCase();
        String email = request.email().trim().toLowerCase();
        if (users.existsById(run) || users.findByEmailIgnoreCase(email).isPresent()) {
            throw new AccountAlreadyExistsException();
        }
        UserAccount user = users.save(new UserAccount(
            run,
            request.firstName().trim(),
            request.lastName().trim(),
            email,
            passwordEncoder.encode(request.password()),
            request.birthDate(),
            UserRole.CLIENTE,
            request.region(),
            request.commune(),
            request.address().trim(),
            request.promoCode()
        ));
        return createSession(user, UUID.randomUUID(), clock.instant());
    }

    @Transactional
    public Optional<IssuedSession> refresh(String rawRefreshToken) {
        Instant now = clock.instant();
        Optional<RefreshToken> storedToken = refreshTokens.findByTokenHashForUpdate(hashToken(rawRefreshToken));
        if (storedToken.isEmpty()) {
            return Optional.empty();
        }

        RefreshToken token = storedToken.get();
        if (token.getRevokedAt() != null) {
            revokeActiveFamily(token.getFamilyId(), now);
            return Optional.empty();
        }
        if (!token.getExpiresAt().isAfter(now)) {
            token.revoke(now);
            return Optional.empty();
        }

        UserAccount user = token.getUser();
        String nextRefreshToken = newRefreshToken();
        String nextTokenHash = hashToken(nextRefreshToken);
        token.revoke(now);
        refreshTokens.save(new RefreshToken(
            nextTokenHash,
            token.getFamilyId(),
            user,
            now,
            now.plus(refreshTokenTtl)
        ));
        return Optional.of(createResponse(user, nextRefreshToken));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokens.findByTokenHashForUpdate(hashToken(rawRefreshToken))
            .ifPresent(token -> revokeActiveFamily(token.getFamilyId(), clock.instant()));
    }

    private IssuedSession createSession(UserAccount user, UUID familyId, Instant now) {
        String rawRefreshToken = newRefreshToken();
        refreshTokens.save(new RefreshToken(
            hashToken(rawRefreshToken),
            familyId,
            user,
            now,
            now.plus(refreshTokenTtl)
        ));
        return createResponse(user, rawRefreshToken);
    }

    private IssuedSession createResponse(UserAccount user, String rawRefreshToken) {
        JwtTokenService.IssuedAccessToken accessToken = jwtTokens.issue(user);
        AuthenticatedUser authenticatedUser = new AuthenticatedUser(
            user.getRun(),
            user.getFirstName(),
            user.getLastName(),
            user.getEmail(),
            user.getBirthDate(),
            user.getRole(),
            user.getRegion(),
            user.getCommune(),
            user.getAddress(),
            user.getPromoCode(),
            user.getFreeCakeYear()
        );
        return new IssuedSession(new AuthResponse(
            accessToken.value(),
            "Bearer",
            Duration.between(clock.instant(), accessToken.expiresAt()).getSeconds(),
            authenticatedUser
        ), rawRefreshToken);
    }

    private void revokeActiveFamily(UUID familyId, Instant now) {
        refreshTokens.findActiveByFamilyIdForUpdate(familyId)
            .forEach(token -> token.revoke(now));
    }

    private String newRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required to store refresh tokens safely.", exception);
        }
    }

    public static final class InvalidCredentialsException extends RuntimeException {
        public InvalidCredentialsException() {
            super("Credenciales inválidas.");
        }
    }

    public static final class AccountAlreadyExistsException extends RuntimeException {
        public AccountAlreadyExistsException() {
            super("El RUN o correo ya está registrado.");
        }
    }

    public record IssuedSession(AuthResponse response, String refreshToken) {}
}
