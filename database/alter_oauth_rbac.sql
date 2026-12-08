-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : alter_oauth_rbac.sql
--  Purpose   : Add the application user table for Google OAuth login with
--              Role-Based Access Control (RBAC) - Deliverable: "Google OAuth
--              with RBAC. Each project must have Admin and Normal User roles".
--
--              Roles: ADMIN (shaileshuniv@gmail.com)
--                     USER  (shaileshunivpg@gmail.com)
--
--              This table is application-driven (not part of the UML class
--              diagram), the same way username/password were added earlier.
--
--  Prereq    : create_bill_history.sql + alter_bill_history.sql executed.
-- =============================================================================

USE studentDB;

-- Application users authenticated by Google OAuth 2.0.
-- One row per Google account that is allowed to sign in.
CREATE TABLE IF NOT EXISTS app_users (
    email        VARCHAR(100) NOT NULL               COMMENT 'Google account email - PK (natural key)',
    full_name    VARCHAR(100) NULL                   COMMENT 'Name from the Google profile',
    role         VARCHAR(20)  NOT NULL               COMMENT 'RBAC role: ADMIN or USER',
    token_epoch  INT          NOT NULL DEFAULT 0     COMMENT 'Session epoch - increment to revoke all access tokens',
    picture_url  VARCHAR(500) NULL                   COMMENT 'Google profile picture URL',
    last_login_at DATETIME     NULL                 COMMENT 'Last successful Google login',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Row creation time',

    CONSTRAINT pk_app_users       PRIMARY KEY (email),
    CONSTRAINT chk_app_users_role CHECK (role IN ('ADMIN', 'USER'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Google OAuth users and their RBAC role (app-specific, not in class diagram)';

-- Students are linked to OAuth users by matching email
-- (students.email <-> app_users.email), so the normal user must be the owner
-- of the seeded student record.
