package com.student.billhistory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Application user authenticated via Google OAuth 2.0, with its RBAC role.
 *
 * <p>Application-driven table ({@code app_users}) - not part of the UML class
 * diagram, created by {@code database/alter_oauth_rbac.sql}. The role is
 * derived from the email allow-lists configured in
 * {@code application.properties} ({@code app.security.admin-emails} /
 * {@code app.security.user-emails}) on every successful login.</p>
 *
 * <p>Links to bill data through {@code students.email}, not by a hard FK.</p>
 *
 * @see com.student.billhistory.repository.AppUserRepository
 */
@Entity
@Table(name = "app_users")
@Getter
@Setter
@NoArgsConstructor
public class AppUser {

    public enum Role {
        ADMIN, USER
    }

    /** PK - the Google account email. */
    @Id
    @Column(name = "email", length = 100, nullable = false)
    private String email;

    /** Display name from the Google profile. */
    @Column(name = "full_name", length = 100)
    private String fullName;

    /** RBAC role assigned by the email whitelist. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    /**
     * Session epoch - incremented by the admin console to ban all access tokens
     * issued before the increment. Every JWT carries this value in its "epoch" claim.
     */
    @Column(name = "token_epoch", nullable = false)
    private Integer tokenEpoch;

    /** Google profile picture URL. */
    @Column(name = "picture_url", length = 500)
    private String pictureUrl;

    /** Last successful Google login. */
    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    /** Row creation time. */
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    void onUpdate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}