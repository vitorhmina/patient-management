package com.pm.authservice.repository;

import com.pm.authservice.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {

    /**
     * Marks the token as used, unless it already was. Done in one statement, so when two
     * requests send the same token at once, only one of them gets 1 back.
     */
    @Modifying
    @Query("update RefreshToken t set t.usedAt = :now where t.tokenHash = :tokenHash and t.usedAt is null")
    int markUsed(String tokenHash, Instant now);
}
