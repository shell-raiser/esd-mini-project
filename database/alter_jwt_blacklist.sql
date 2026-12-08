-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : alter_jwt_blacklist.sql
--  Purpose   : Add the JWT blacklist table for token revocation.
--              Supports stateless JWT authentication with server-side revocation.
--
--              When a user logs out or an admin revokes sessions, the token's
--              JTI (JWT ID) is stored here with its expiration. The authentication
--              filter checks this table on every request.
--
--  Prereq    : create_bill_history.sql + alter_bill_history.sql + alter_oauth_rbac.sql
-- =============================================================================

USE studentDB;

-- JWT Blacklist: stores revoked token JTIs for invalidation
CREATE TABLE IF NOT EXISTS jwt_blacklist (
    jti           VARCHAR(36)  NOT NULL               COMMENT 'JWT ID claim - PK (UUID)',
    subject       VARCHAR(100) NOT NULL               COMMENT 'Token subject (user email)',
    expires_at    DATETIME     NOT NULL               COMMENT 'Original token expiration (for cleanup)',
    reason        VARCHAR(50)  NULL                   COMMENT 'Revocation reason: logout, admin_revoke, token_refresh',
    blacklisted_at DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'When the token was blacklisted',

    CONSTRAINT pk_jwt_blacklist PRIMARY KEY (jti),
    INDEX idx_jwt_blacklist_subject (subject),
    INDEX idx_jwt_blacklist_expires (expires_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Blacklisted JWT tokens for revocation (shared across server instances)';

-- Verification
DESCRIBE jwt_blacklist;