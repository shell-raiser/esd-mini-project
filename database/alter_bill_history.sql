-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : alter_bill_history.sql
--  Purpose   : Forward-only schema evolution ON TOP of create_bill_history.sql.
--              Contains only additive, application-driven changes that are
--              NOT part of the UML class diagram but are required by the
--              implemented features (login + PDF receipts).
--
--  Prereq    : create_bill_history.sql must have been executed first.
--  Run order : 1) create_bill_history.sql
--              2) alter_bill_history.sql   <-- this file
--              3) insert_bill_history.sql
--
--  NOTE      : MySQL does not support "ADD COLUMN IF NOT EXISTS", so this file
--              is written to be executed exactly once against a schema created
--              by the create script.
-- =============================================================================

USE studentDB;

-- =============================================================================
--  1. Authentication columns on students
--     Rationale : the app has a login flow (/api/auth/login) but the class
--                 diagram does not model credentials. Added here rather than
--                 modifying the class-diagram schema in the create script.
--     TODO      : hash passwords (BCrypt) before going beyond the mini project.
-- =============================================================================
ALTER TABLE students
    ADD COLUMN username VARCHAR(50) NOT NULL COMMENT 'App-specific: login id (not in class diagram)' AFTER last_name,
    ADD COLUMN password VARCHAR(100) NOT NULL COMMENT 'App-specific: login secret, plain text for mini project' AFTER username;

ALTER TABLE students
    ADD CONSTRAINT uq_students_username UNIQUE (username);

-- =============================================================================
--  2. Payment audit columns required by the receipt/PDF feature
--     Rationale : the receipt prints mode, transaction reference and receipt
--                 number; the class diagram's Student_Payment only models
--                 description/amount/payment_date.
-- =============================================================================
ALTER TABLE student_payment
    ADD COLUMN payment_mode   VARCHAR(30) COMMENT 'App-specific: Online/Card/UPI/Cash (not in class diagram)' AFTER payment_date,
    ADD COLUMN transaction_id VARCHAR(64) COMMENT 'App-specific: gateway transaction reference' AFTER payment_mode,
    ADD COLUMN receipt_number VARCHAR(20) COMMENT 'App-specific: printed receipt number' AFTER transaction_id;

ALTER TABLE student_payment
    ADD CONSTRAINT uq_student_payment_receipt_number UNIQUE (receipt_number);

-- =============================================================================
--  3. Performance indexes for the app's read paths
--     (FK columns already get indexes from InnoDB; these cover the extra
--      sort/filter paths used by the service layer.)
-- =============================================================================
CREATE INDEX idx_student_payment_student_date
    ON student_payment (student_id, payment_date);

CREATE INDEX idx_student_bills_bill
    ON student_bills (bill_id);

-- =============================================================================
--  4. Planned (commented) - to be enabled when the referenced classes are
--     implemented in future modules of the Academic-ERP.
-- =============================================================================
-- Requires table: domains (domain_id)
-- ALTER TABLE students
--     ADD CONSTRAINT fk_students_domain FOREIGN KEY (domain) REFERENCES domains (domain_id);

-- Requires table: specialisation (specialisation_id)
-- ALTER TABLE students
--     ADD CONSTRAINT fk_students_specialisation FOREIGN KEY (specialisation) REFERENCES specialisation (specialisation_id);

-- Requires table: placement (id)
-- ALTER TABLE students
--     ADD CONSTRAINT fk_students_placement FOREIGN KEY (placement_id) REFERENCES placement (id);
