package com.pm.authservice.service;

import com.pm.authservice.dto.LoginRequestDTO;
import com.pm.authservice.dto.LoginResponseDTO;
import com.pm.authservice.model.Role;
import com.pm.authservice.model.User;
import com.pm.authservice.repository.UserRepository;
import com.pm.authservice.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(properties = "jwt.secret=" + AuthServiceTest.KEY)
class AuthServiceTest {

    static final String KEY = "YSB0ZXN0IGtleSB0aGF0IGlzIDMyIGJ5dGVzIGxvbmc="; // "a test key that is 32 bytes long"

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private AuthService authService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String email;

    @BeforeEach
    void addUser() {
        email = "user-" + UUID.randomUUID() + "@test.com";
        userRepository.save(User.builder()
                .email(email)
                .password(passwordEncoder.encode("password123"))
                .role(Role.ADMIN)
                .build());
    }

    @Test
    void correctPasswordReturnsTokensWithTheUsersRole() {
        LoginResponseDTO tokens = authService.authenticate(login(email, "password123")).orElseThrow();

        assertThat(authService.validateToken(tokens.accessToken())).contains("ADMIN");
        assertThat(tokens.refreshToken()).isNotBlank();
        assertThat(tokens.expiresIn()).isEqualTo(Duration.ofMinutes(15).toSeconds());
    }

    @Test
    void wrongPasswordOrUnknownUserReturnsNoTokens() {
        assertThat(authService.authenticate(login(email, "wrong-password"))).isEmpty();
        assertThat(authService.authenticate(login("nobody@test.com", "password123"))).isEmpty();
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        LoginResponseDTO tokens = authService.authenticate(login(email, "password123")).orElseThrow();
        JwtUtil otherKey = new JwtUtil(Base64.getEncoder().encodeToString("another key, also 32 bytes long!".getBytes()),
                Duration.ofMinutes(15));

        String forged = otherKey.generateToken(email, "ADMIN", sessionOf(tokens));

        assertThat(authService.validateToken(forged)).isEmpty();
        assertThat(authService.validateToken("not-a-token")).isEmpty();
    }

    @Test
    void refreshTokenGivesNewTokensOnlyOnce() {
        LoginResponseDTO login = authService.authenticate(login(email, "password123")).orElseThrow();

        LoginResponseDTO refreshed = authService.refresh(login.refreshToken()).orElseThrow();

        assertThat(refreshed.refreshToken()).isNotEqualTo(login.refreshToken());
        assertThat(authService.validateToken(refreshed.accessToken())).contains("ADMIN");
        assertThat(authService.refresh("not-a-refresh-token")).isEmpty();
    }

    @Test
    void usingARefreshTokenTwiceEndsTheSession() {
        LoginResponseDTO login = authService.authenticate(login(email, "password123")).orElseThrow();
        LoginResponseDTO refreshed = authService.refresh(login.refreshToken()).orElseThrow();

        assertThat(authService.refresh(login.refreshToken())).isEmpty();

        assertThat(authService.validateToken(refreshed.accessToken())).isEmpty();
        assertThat(authService.refresh(refreshed.refreshToken())).isEmpty();
    }

    @Test
    void logoutStopsTheAccessAndRefreshTokens() {
        LoginResponseDTO login = authService.authenticate(login(email, "password123")).orElseThrow();
        LoginResponseDTO other = authService.authenticate(login(email, "password123")).orElseThrow();

        authService.logout(login.refreshToken());

        assertThat(authService.validateToken(login.accessToken())).isEmpty();
        assertThat(authService.refresh(login.refreshToken())).isEmpty();
        assertThat(authService.validateToken(other.accessToken())).as("other logins stay").contains("ADMIN");
    }

    @Test
    void expiredAccessTokenIsRejected() {
        LoginResponseDTO login = authService.authenticate(login(email, "password123")).orElseThrow();
        String expired = new JwtUtil(KEY, Duration.ofSeconds(-1)).generateToken(email, "ADMIN", sessionOf(login));

        assertThat(authService.validateToken(expired)).isEmpty();
    }

    private static UUID sessionOf(LoginResponseDTO tokens) {
        return new JwtUtil(KEY, Duration.ofMinutes(15)).validateToken(tokens.accessToken()).sessionId();
    }

    private static LoginRequestDTO login(String email, String password) {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }
}
