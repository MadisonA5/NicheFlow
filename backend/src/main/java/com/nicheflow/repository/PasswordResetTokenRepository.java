package com.nicheflow.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nicheflow.model.PasswordResetToken;

public interface PasswordResetTokenRepository
        extends JpaRepository<PasswordResetToken, Long> {

    @Modifying
    @Query("delete from PasswordResetToken token where token.user.id = :userId")
    void deleteForUserId(@Param("userId") Long userId);

    Optional<PasswordResetToken> findByTokenHashAndExpiresAtAfterAndUsedAtIsNull(
            String tokenHash, Instant now);

    @Modifying
    @Query("""
            update PasswordResetToken token
            set token.usedAt = :now
            where token.id = :id
                and token.usedAt is null
                and token.expiresAt > :now
            """)
    int consumeIfValid(@Param("id") Long id, @Param("now") Instant now);
}
