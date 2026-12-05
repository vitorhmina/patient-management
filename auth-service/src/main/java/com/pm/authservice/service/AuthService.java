package com.pm.authservice.service;

import com.pm.authservice.dto.LoginRequestDTO;
import com.pm.authservice.dto.LoginResponseDTO;
import com.pm.authservice.model.RefreshToken;
import com.pm.authservice.model.User;
import com.pm.authservice.model.UserSession;
import com.pm.authservice.repository.RefreshTokenRepository;
import com.pm.authservice.repository.UserSessionRepository;
import com.pm.authservice.util.JwtUtil;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.Optional;

/**
 * Logging in starts a session and returns a short-lived access token and a refresh token.
 * Each refresh token works once and is replaced by a new one. If one is used twice, someone
 * has a copy, so the whole session ends. Logging out ends the session, and the access tokens
 * stop working straight away because /validate checks the session.
 */
@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final UserSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final Duration sessionLifetime;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, JwtUtil jwtUtil,
                       UserSessionRepository sessions, RefreshTokenRepository refreshTokens,
                       @Value("${auth.session-lifetime:7d}") Duration sessionLifetime) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.sessionLifetime = sessionLifetime;
    }

    @Transactional
    public Optional<LoginResponseDTO> authenticate(LoginRequestDTO request) {
        return userService.findByEmail(request.getEmail())
                .filter(u -> passwordEncoder.matches(request.getPassword(), u.getPassword()))
                .map(this::startSession);
    }

    /** Swaps a refresh token for new tokens. Returns nothing if the token is unknown, used or its session has ended. */
    @Transactional
    public Optional<LoginResponseDTO> refresh(String refreshToken) {
        String hash = hash(refreshToken);
        Optional<RefreshToken> stored = refreshTokens.findById(hash);
        if (stored.isEmpty()) {
            return Optional.empty();
        }
        UserSession session = stored.get().getSession();
        Instant now = Instant.now();
        if (!session.isActive(now)) {
            return Optional.empty();
        }
        if (refreshTokens.markUsed(hash, now) == 0) {
            session.revoke(now);
            return Optional.empty();
        }
        return Optional.of(issueTokens(session));
    }

    /** Ends the session the refresh token belongs to. Unknown tokens are ignored. */
    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findById(hash(refreshToken))
                .ifPresent(token -> token.getSession().revoke(Instant.now()));
    }

    /** Returns the user's role, or nothing if the token isn't valid or its session has ended. */
    @Transactional(readOnly = true)
    public Optional<String> validateToken(String token) {
        JwtUtil.TokenClaims claims;
        try {
            claims = jwtUtil.validateToken(token);
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
        Instant now = Instant.now();
        return sessions.findById(claims.sessionId())
                .filter(session -> session.isActive(now))
                .map(session -> claims.role());
    }

    private LoginResponseDTO startSession(User user) {
        Instant now = Instant.now();
        UserSession session = sessions.save(new UserSession(user, now, now.plus(sessionLifetime)));
        return issueTokens(session);
    }

    private LoginResponseDTO issueTokens(UserSession session) {
        User user = session.getUser();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(hash(refreshToken), session));

        String accessToken = jwtUtil.generateToken(user.getEmail(), user.getRole().name(), session.getId());
        return new LoginResponseDTO(accessToken, refreshToken, jwtUtil.lifetime().toSeconds());
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
