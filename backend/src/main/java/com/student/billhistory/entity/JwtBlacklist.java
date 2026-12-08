package com.student.billhistory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Blacklisted JWT tokens for revocation.
 * 
 * <p>When a user logs out or an admin revokes a token, the token's JTI (JWT ID)
 * is stored here with its expiration time. The {@link JwtAuthenticationFilter}
 * checks this table on every request and rejects blacklisted tokens.</p>
 * 
 * <p>Created by {@code database/alter_jwt_blacklist.sql}.</p>
 */
@Entity
@Table(name = "jwt_blacklist")
@Getter
@Setter
@NoArgsConstructor
public class JwtBlacklist {

    /** The JTI (JWT ID) claim from the token. */
    @Id
    @Column(name = "jti", length = 36, nullable = false)
    private String jti;

    /** The subject (user email) of the blacklisted token. */
    @Column(name = "subject", length = 100, nullable = false)
    private String subject;

    /** When the token expires (original exp claim). Used for cleanup. */
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /** Reason for blacklisting (e.g., "logout", "admin_revoke", "token_refresh"). */
    @Column(name = "reason", length = 50)
    private String reason;

    /** When the token was blacklisted. */
    @Column(name = "blacklisted_at", nullable = false)
    private LocalDateTime blacklistedAt;

    @PrePersist
    void onCreate() {
        if (blacklistedAt == null) {
            blacklistedAt = LocalDateTime.now();
        }
    }
}