package com.student.billhistory.repository;

import com.student.billhistory.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for refresh tokens.
 * 
 * <p>Supports token rotation, revocation, and cleanup.</p>
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {

    /**
     * Find a valid (non-revoked, non-expired) refresh token by its ID.
     */
    @Query("SELECT r FROM RefreshToken r WHERE r.tokenId = :tokenId AND r.revoked = false AND r.expiresAt > :now")
    Optional<RefreshToken> findValidByTokenId(@Param("tokenId") String tokenId, @Param("now") LocalDateTime now);

    /**
     * Find all valid refresh tokens for a user.
     */
    @Query("SELECT r FROM RefreshToken r WHERE r.subject = :subject AND r.revoked = false AND r.expiresAt > :now")
    List<RefreshToken> findValidBySubject(@Param("subject") String subject, @Param("now") LocalDateTime now);

    /**
     * Revoke all refresh tokens for a user (logout all devices).
     */
    @Modifying
    @Transactional
    @Query("UPDATE RefreshToken r SET r.revoked = true WHERE r.subject = :subject AND r.revoked = false")
    int revokeAllBySubject(@Param("subject") String subject);

    /**
     * Delete expired refresh tokens (cleanup job).
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM RefreshToken r WHERE r.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now);

    /**
     * Count valid refresh tokens for a user.
     */
    @Query("SELECT COUNT(r) FROM RefreshToken r WHERE r.subject = :subject AND r.revoked = false AND r.expiresAt > :now")
    long countValidBySubject(@Param("subject") String subject, @Param("now") LocalDateTime now);
}