-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : alter_token_epoch.sql
--  Purpose   : Add a session/token epoch to app_users so the admin console can
--              ban all currently issued JWTs for a user by incrementing it.
--              Each access token carries the epoch at issue time; a mismatch
--              makes the token invalid immediately (stateless revocation).
--
--  Prereq    : alter_oauth_rbac.sql (app_users table) already executed.
--  Idempotent: safe if app_users already has token_epoch (fresh schemas where
--              alter_oauth_rbac.sql creates it directly).
-- =============================================================================

USE studentDB;

DELIMITER $$
DROP PROCEDURE IF EXISTS esd_add_token_epoch $$
CREATE PROCEDURE esd_add_token_epoch()
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = 'studentDB' AND TABLE_NAME = 'app_users'
                     AND COLUMN_NAME = 'token_epoch') THEN
        ALTER TABLE app_users
            ADD COLUMN token_epoch INT NOT NULL DEFAULT 0
            COMMENT 'Session epoch - increment to revoke all access tokens' AFTER role;
    END IF;
END $$
DELIMITER ;

CALL esd_add_token_epoch();
DROP PROCEDURE IF EXISTS esd_add_token_epoch;

SELECT email, role, token_epoch FROM app_users;
