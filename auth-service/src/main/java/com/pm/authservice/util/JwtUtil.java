package com.pm.authservice.util;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtUtil {

    private final SecretKey secretKey;
    private final Duration lifetime;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${auth.access-token-lifetime:15m}") Duration lifetime) {
        byte[] keyBytes = Base64.getDecoder().decode(secret.getBytes(StandardCharsets.UTF_8));
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.lifetime = lifetime;
    }

    public Duration lifetime() {
        return lifetime;
    }

    public String generateToken(String email, String role, UUID sessionId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .claim("sid", sessionId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(lifetime)))
                .signWith(secretKey)
                .compact();
    }

    /** Checks the signature and expiry, and returns what the token says about the user. */
    public TokenClaims validateToken(String token) {
        var claims = Jwts.parser().verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String role = claims.get("role", String.class);
        String sessionId = claims.get("sid", String.class);
        if (role == null || sessionId == null) {
            throw new JwtException("Token is missing the role or session");
        }
        try {
            return new TokenClaims(role, UUID.fromString(sessionId));
        } catch (IllegalArgumentException e) {
            throw new JwtException("Token has an invalid session id");
        }
    }

    public record TokenClaims(String role, UUID sessionId) {
    }
}
