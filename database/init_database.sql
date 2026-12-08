-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : init_database.sql
--  Purpose   : Complete database initialization - runs all migrations in order.
--              Run this single script to set up the entire schema and seed data.
-- =============================================================================

-- Create database and base schema
SOURCE create_bill_history.sql;

-- Add application-specific columns (receipt metadata, indexes)
SOURCE alter_bill_history.sql;

-- Remove legacy local login columns (auth is Google OAuth only)
SOURCE alter_remove_legacy_login.sql;

-- Seed static bill/student/payment data
SOURCE insert_bill_history.sql;

-- OAuth 2.0 / RBAC tables (app_users, allow-lists)
SOURCE alter_oauth_rbac.sql;

-- Seed default admin/user accounts
SOURCE insert_oauth_rbac.sql;

-- JWT blacklist table for access token revocation
SOURCE alter_jwt_blacklist.sql;

-- Refresh token table for JWT rotation
SOURCE alter_refresh_token.sql;

-- Session epoch for admin token revocation
SOURCE alter_token_epoch.sql;

-- Verification
SELECT 'Database initialization complete!' AS status;
SHOW TABLES;