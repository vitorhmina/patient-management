package com.pm.authservice.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** A refresh token, stored as a hash. Each one can be swapped for new tokens once. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    @Column(length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id")
    private UserSession session;

    private Instant usedAt;

    public RefreshToken(String tokenHash, UserSession session) {
        this.tokenHash = tokenHash;
        this.session = session;
    }
}
