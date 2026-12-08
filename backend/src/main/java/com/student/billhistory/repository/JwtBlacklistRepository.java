package com.student.billhistory.repository;

import com.student.billhistory.entity.JwtBlacklist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repository for blacklisted JWT tokens.
 * 
 * <p>Provides efficient lookup by JTI and cleanup of expired entries.</p>
 */
public interface JwtBlacklistRepository extends JpaRepository<JwtBlacklist, String> {

    /**
     * Check if a token is blacklisted by its JTI.
     */
    boolean existsByJti(String jti);

    /**
     * Find a blacklisted token by JTI.
     */
    Optional<JwtBlacklist> findByJti(String jti);

    /**
     * Delete all expired blacklist entries (cleanup job).
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM JwtBlacklist j WHERE j.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now);

    /**
     * Count blacklisted tokens for a specific user.
     */
    long countBySubject(String subject);

    /**
     * Delete all blacklisted tokens for a specific user (admin revoke all sessions).
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM JwtBlacklist j WHERE j.subject = :subject")
    int deleteBySubject(@Param("subject") String subject);
}