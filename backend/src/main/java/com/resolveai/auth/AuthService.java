package com.resolveai.auth;

import com.resolveai.audit.AuditService;
import com.resolveai.common.BusinessException;
import com.resolveai.common.Role;
import com.resolveai.config.ResolveAiProperties;
import com.resolveai.user.Organization;
import com.resolveai.user.OrganizationRepository;
import com.resolveai.user.User;
import com.resolveai.user.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    public static final String REFRESH_COOKIE_NAME = "refreshToken";

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordValidator passwordValidator;
    private final LoginRateLimiter rateLimiter;
    private final AuditService auditService;
    private final ResolveAiProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       OrganizationRepository organizationRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       PasswordValidator passwordValidator,
                       LoginRateLimiter rateLimiter,
                       AuditService auditService,
                       ResolveAiProperties properties) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.passwordValidator = passwordValidator;
        this.rateLimiter = rateLimiter;
        this.auditService = auditService;
        this.properties = properties;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        passwordValidator.assertValid(request.password());
        if (userRepository.existsByEmail(request.email().toLowerCase())) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email already registered");
        }
        Organization org = new Organization();
        org.setName(request.organizationName());
        org = organizationRepository.save(org);

        User user = new User();
        user.setEmail(request.email().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setRole(Role.CUSTOMER);
        user.setOrganization(org);
        user = userRepository.save(user);

        auditService.log(user.getId(), "USER_REGISTERED", "User", user.getId(), null, null,
                "Customer registered: " + user.getEmail());
        return new RegisterResponse(user.getId(), user.getEmail(), user.getRole());
    }

    @Transactional
    public LoginResponse login(LoginRequest request, HttpServletResponse response) {
        String email = request.email().toLowerCase();
        if (!rateLimiter.isAllowed(email)) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many login attempts. Try again later.");
        }
        User user = userRepository.findByEmail(email)
                .filter(User::isActive)
                .orElseThrow(() -> {
                    rateLimiter.recordFailure(email);
                    auditService.log(null, "LOGIN_FAILED", "User", UUID.randomUUID(), null, null,
                            "Failed login for " + email);
                    return new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials");
                });
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            rateLimiter.recordFailure(email);
            auditService.log(user.getId(), "LOGIN_FAILED", "User", user.getId(), null, null,
                    "Failed login for " + email);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials");
        }
        rateLimiter.reset(email);
        String accessToken = jwtService.generateAccessToken(user);
        issueRefreshToken(user, response);
        auditService.log(user.getId(), "LOGIN_SUCCESS", "User", user.getId(), null, null,
                "User logged in: " + email);
        return new LoginResponse(accessToken, jwtService.accessTokenExpirationSeconds(),
                new LoginResponse.UserSummary(user.getId(), user.getEmail(), user.getRole(),
                        user.getFirstName(), user.getLastName()));
    }

    @Transactional
    public LoginResponse refresh(String rawRefreshToken, HttpServletResponse response) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH", "Refresh token missing");
        }
        RefreshToken token = refreshTokenRepository.findByTokenHash(hashToken(rawRefreshToken))
                .filter(t -> !t.isRevoked() && !t.isExpired())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH",
                        "Invalid or expired refresh token"));
        User user = token.getUser();
        token.setRevoked(true);
        refreshTokenRepository.save(token);
        String accessToken = jwtService.generateAccessToken(user);
        issueRefreshToken(user, response);
        return new LoginResponse(accessToken, jwtService.accessTokenExpirationSeconds(),
                new LoginResponse.UserSummary(user.getId(), user.getEmail(), user.getRole(),
                        user.getFirstName(), user.getLastName()));
    }

    @Transactional
    public void logout(UUID userId, String rawRefreshToken, HttpServletResponse response) {
        if (rawRefreshToken != null) {
            refreshTokenRepository.findByTokenHash(hashToken(rawRefreshToken))
                    .ifPresent(token -> {
                        token.setRevoked(true);
                        refreshTokenRepository.save(token);
                    });
        }
        refreshTokenRepository.revokeAllForUser(userId);
        clearRefreshCookie(response);
        auditService.log(userId, "LOGOUT", "User", userId, null, null, "User logged out");
    }

    /**
     * Always returns success to avoid email enumeration. In development the reset
     * link is written to application logs (not returned in the API response).
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = request.email().toLowerCase();
        userRepository.findByEmail(email).filter(User::isActive).ifPresent(user -> {
            String raw = generateRawToken();
            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setTokenHash(hashToken(raw));
            resetToken.setExpiresAt(Instant.now().plusSeconds(3600));
            passwordResetTokenRepository.save(resetToken);

            String resetUrl = "http://localhost:3000/forgot-password?token=" + raw;
            log.info("DEV password reset link for {}: {}", email, resetUrl);
            auditService.log(user.getId(), "PASSWORD_RESET_REQUESTED", "User", user.getId(), null, null,
                    "Password reset requested");
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        passwordValidator.assertValid(request.newPassword());
        PasswordResetToken token = passwordResetTokenRepository.findByTokenHash(hashToken(request.token()))
                .filter(t -> !t.isUsed() && !t.isExpired())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN",
                        "Invalid or expired password reset token"));
        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        token.setUsed(true);
        passwordResetTokenRepository.save(token);
        refreshTokenRepository.revokeAllForUser(user.getId());
        auditService.log(user.getId(), "PASSWORD_RESET_COMPLETED", "User", user.getId(), null, null,
                "Password reset completed");
    }

    private void issueRefreshToken(User user, HttpServletResponse response) {
        String raw = generateRawToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hashToken(raw));
        refreshToken.setExpiresAt(Instant.now().plusSeconds(properties.jwt().refreshTokenExpirationDays() * 86400L));
        refreshTokenRepository.save(refreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE,
                refreshCookie(raw, Duration.ofDays(properties.jwt().refreshTokenExpirationDays())).toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString());
    }

    /**
     * Builds the refresh cookie. Uses {@link ResponseCookie} rather than the servlet {@code Cookie},
     * which cannot express SameSite — and SameSite is exactly what a cross-site dashboard needs.
     */
    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(properties.cookie().secure())
                .sameSite(properties.cookie().sameSite())
                .path("/api/v1/auth")
                .maxAge(maxAge)
                .build();
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hashToken(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public record RegisterRequest(String email, String password, String firstName, String lastName,
                                  String organizationName) {}

    public record RegisterResponse(UUID id, String email, Role role) {}

    public record LoginRequest(String email, String password) {}

    public record LoginResponse(String accessToken, long expiresIn, UserSummary user) {
        public record UserSummary(UUID id, String email, Role role, String firstName, String lastName) {}
    }

    public record ForgotPasswordRequest(String email) {}

    public record ResetPasswordRequest(String token, String newPassword) {}
}
