-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : alter_refresh_token.sql
--  Purpose   : Add the refresh token table for JWT token rotation.
--              Supports long-lived refresh tokens with rotation and revocation.
--
--  Prereq    : create_bill_history.sql + alter_bill_history.sql + alter_oauth_rbac.sql + alter_jwt_blacklist.sql
-- =============================================================================

USE studentDB;

-- Refresh Tokens: stores long-lived refresh tokens for JWT rotation
CREATE TABLE IF NOT EXISTS refresh_tokens (
    token_id          VARCHAR(36)  NOT NULL               COMMENT 'Token UUID - PK',
    subject           VARCHAR(100) NOT NULL               COMMENT 'Token subject (user email)',
    token_hash        VARCHAR(64)  NOT NULL               COMMENT 'SHA-256 hash of the raw token',
    expires_at        DATETIME     NOT NULL               COMMENT 'Token expiration time',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Token creation time',
    last_used_at      DATETIME     NULL                   COMMENT 'Last time token was used (for rotation)',
    revoked           BOOLEAN      NOT NULL DEFAULT FALSE COMMENT 'Whether token has been revoked/replaced',
    replaced_by_token_id VARCHAR(36) NULL                 COMMENT 'Token ID that replaced this one (rotation chain)',
    user_agent        VARCHAR(500) NULL                   COMMENT 'Client user agent string',
    ip_address        VARCHAR(45)  NULL                   COMMENT 'Client IP address (IPv4 or IPv6)',

    CONSTRAINT pk_refresh_tokens PRIMARY KEY (token_id),
    INDEX idx_refresh_tokens_subject (subject),
    INDEX idx_refresh_tokens_expires (expires_at),
    INDEX idx_refresh_tokens_revoked (revoked),
    INDEX idx_refresh_tokens_hash (token_hash)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Refresh tokens for JWT rotation (shared across server instances)';

-- Verification
DESCRIBE refresh_tokens;