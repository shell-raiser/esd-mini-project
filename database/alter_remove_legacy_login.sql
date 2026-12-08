-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : alter_remove_legacy_login.sql
--  Purpose   : Remove the legacy username/password columns from `students`.
--              Authentication is Google OAuth only; credentials live in the
--              Google identity provider, not in the Academic-ERP database.
--              Keeping plaintext credentials in MySQL is a security risk.
--
--  Prereq    : create_bill_history.sql must have been executed.
--  Idempotent: safe on both old schemas (columns present) and fresh schemas
--              where alter_bill_history.sql no longer adds them.
-- =============================================================================

USE studentDB;

DELIMITER $$
DROP PROCEDURE IF EXISTS esd_drop_legacy_login $$
CREATE PROCEDURE esd_drop_legacy_login()
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = 'studentDB' AND TABLE_NAME = 'students'
                 AND COLUMN_NAME = 'username') THEN
        ALTER TABLE students DROP COLUMN username; -- also drops uq_students_username
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = 'studentDB' AND TABLE_NAME = 'students'
                 AND COLUMN_NAME = 'password') THEN
        ALTER TABLE students DROP COLUMN password;
    END IF;
END $$
DELIMITER ;

CALL esd_drop_legacy_login();
DROP PROCEDURE IF EXISTS esd_drop_legacy_login;

SELECT 'Legacy student login columns removed (if present)' AS status;
