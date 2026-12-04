package com.pm.authservice.service;

import com.pm.authservice.dto.LoginRequestDTO;
import com.pm.authservice.model.Role;
import com.pm.authservice.model.User;
import com.pm.authservice.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Base64;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final UserService userService = mock(UserService.class);
    private final AuthService authService =
            new AuthService(userService, passwordEncoder, jwtUtil("a test key that is 32 bytes long"));

    @BeforeEach
    void addUser() {
        User user = User.builder()
                .email("user@test.com")
                .password(passwordEncoder.encode("password123"))
                .role(Role.ADMIN)
                .build();
        when(userService.findByEmail("user@test.com")).thenReturn(Optional.of(user));
    }

    @Test
    void correctPasswordReturnsTokenWithTheUsersRole() {
        Optional<String> token = authService.authenticate(login("user@test.com", "password123"));

        assertThat(token).hasValueSatisfying(t -> assertThat(authService.validateToken(t)).contains("ADMIN"));
    }

    @Test
    void wrongPasswordOrUnknownUserReturnsNoToken() {
        assertThat(authService.authenticate(login("user@test.com", "wrong-password"))).isEmpty();
        assertThat(authService.authenticate(login("nobody@test.com", "password123"))).isEmpty();
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        String forged = jwtUtil("another key, also 32 bytes long!").generateToken("user@test.com", "ADMIN");

        assertThat(authService.validateToken(forged)).isEmpty();
        assertThat(authService.validateToken("not-a-token")).isEmpty();
    }

    private static JwtUtil jwtUtil(String key) {
        return new JwtUtil(Base64.getEncoder().encodeToString(key.getBytes()));
    }

    private static LoginRequestDTO login(String email, String password) {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }
}
