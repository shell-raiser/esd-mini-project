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
 * Refresh tokens for JWT token rotation.
 * 
 * <p>Refresh tokens are long-lived (e.g., 7 days) and used to obtain new access tokens
 * without re-authenticating. They support rotation (one-time use) and revocation.</p>
 * 
 * <p>Created by {@code database/alter_refresh_token.sql}.</p>
 */
@Entity
@Table(name = "refresh_tokens")
@Getter
@Setter
@NoArgsConstructor
public class RefreshToken {

    /** The token identifier (UUID). */
    @Id
    @Column(name = "token_id", length = 36, nullable = false)
    private String tokenId;

    /** The user email (subject). */
    @Column(name = "subject", length = 100, nullable = false)
    private String subject;

    /** Hashed token value (not stored in plaintext). */
    @Column(name = "token_hash", length = 64, nullable = false)
    private String tokenHash;

    /** When the refresh token expires. */
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /** When the token was created. */
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** When the token was last used (for rotation tracking). */
    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    /** Whether this token has been revoked/replaced. */
    @Column(name = "revoked", nullable = false)
    private boolean revoked = false;

    /** The token that replaced this one (for rotation chain tracking). */
    @Column(name = "replaced_by_token_id", length = 36)
    private String replacedByTokenId;

    /** User agent / device info for debugging. */
    @Column(name = "user_agent", length = 500)
    private String userAgent;

    /** IP address of the client. */
    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (expiresAt == null) {
            expiresAt = LocalDateTime.now().plusDays(7); // default 7 days
        }
    }
}