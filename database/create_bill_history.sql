-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : create_bill_history.sql
--  Purpose   : Create the database and tables for the classes required by the
--              "Student View Bill History" feature, as per the UML class diagram
--              (ESD_Project_UML.jpg - Academic-ERP).
--  Scope     : Students, Bills, Student_Bills, Student_Payment
--  Target    : MySQL 8.x / 9.x (InnoDB, utf8mb4)
--
--  NOTE      : FK columns on `students` that reference out-of-scope classes
--              (Domains, Specialisation, Placement) are created WITHOUT
--              constraints; they will be added when those modules are built.
--
--  Idempotency: CREATE DATABASE IF NOT EXISTS is safe to re-run; tables are
--              dropped first so the script always yields a clean schema.
-- =============================================================================

CREATE DATABASE IF NOT EXISTS studentDB
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE studentDB;

-- Drop in FK-dependency order so the script can be re-run safely
DROP TABLE IF EXISTS student_payment;
DROP TABLE IF EXISTS student_bills;
DROP TABLE IF EXISTS bills;
DROP TABLE IF EXISTS students;

-- =============================================================================
--  Class: Students                    Table: students
--  Attributes mapped 1:1 from the class diagram. student_id is kept as the
--  natural key to match the seeded reference data (STU001, ...).
-- =============================================================================
CREATE TABLE students (
    student_id      VARCHAR(20)   NOT NULL                COMMENT 'PK - class attr: student_id',
    roll_number     VARCHAR(20)   NOT NULL                COMMENT 'Class attr: roll_number (unique, not null)',
    first_name      VARCHAR(50)   NOT NULL                COMMENT 'Class attr: first_name',
    last_name       VARCHAR(50)   NOT NULL                COMMENT 'Class attr: last_name',
    email           VARCHAR(100)  NOT NULL                COMMENT 'Class attr: email (unique, not null)',
    photograph_path VARCHAR(255)  NULL                    COMMENT 'Class attr: photograph_path',
    cgpa            DECIMAL(4,2)  NULL                    COMMENT 'Class attr: cgpa (0.00-10.00)',
    total_credits   INT           NULL                    COMMENT 'Class attr: total_credits',
    graduation_year INT           NULL                    COMMENT 'Class attr: graduation_year',
    domain          VARCHAR(20)   NULL                    COMMENT 'Class FK -> Domains(domain_id) [out of scope, constraint pending]',
    specialisation  VARCHAR(20)   NULL                    COMMENT 'Class FK -> Specialisation(specialisation_id) [out of scope, constraint pending]',
    placement_id    VARCHAR(20)   NULL                    COMMENT 'Class FK -> Placement(id) [out of scope, constraint pending]',

    CONSTRAINT pk_students            PRIMARY KEY (student_id),
    CONSTRAINT uq_students_roll_number UNIQUE (roll_number),
    CONSTRAINT uq_students_email       UNIQUE (email),
    CONSTRAINT chk_students_cgpa       CHECK (cgpa IS NULL OR (cgpa >= 0 AND cgpa <= 10)),
    CONSTRAINT chk_students_grad_year  CHECK (graduation_year IS NULL OR (graduation_year BETWEEN 1900 AND 2100))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Students (UML class: Students)';

-- =============================================================================
--  Class: Bills                       Table: bills
--  Total amount, issue date and deadline live here. Paid/due amounts and the
--  DUE/PARTIALLY_PAID/PAID status are DERIVED from student_payment at read
--  time and are intentionally NOT stored (avoids redundant/inconsistent data).
-- =============================================================================
CREATE TABLE bills (
    id          VARCHAR(20)   NOT NULL               COMMENT 'PK - class attr: id',
    description VARCHAR(255)  NOT NULL               COMMENT 'Class attr: description',
    amount      DECIMAL(10,2) NOT NULL               COMMENT 'Class attr: amount (total bill amount)',
    bill_date   DATE          NULL                   COMMENT 'Class attr: bill_date (date raised)',
    deadline    DATE          NULL                   COMMENT 'Class attr: deadline (payment due date)',

    CONSTRAINT pk_bills         PRIMARY KEY (id),
    CONSTRAINT chk_bills_amount CHECK (amount >= 0),
    INDEX idx_bills_deadline (deadline)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Bills (UML class: Bills)';

-- =============================================================================
--  Class: Student_Bills               Table: student_bills
--  Join entity resolving the Students <-> Bills many-to-many association
--  (FK1: student_id, FK2: bill_id). Surrogate PK per the class diagram, with
--  a uniqueness guard so a bill is issued to a student at most once.
-- =============================================================================
CREATE TABLE student_bills (
    id         BIGINT      NOT NULL AUTO_INCREMENT     COMMENT 'PK - class attr: id (surrogate)',
    student_id VARCHAR(20) NOT NULL                    COMMENT 'Class FK1 -> Students(student_id)',
    bill_id    VARCHAR(20) NOT NULL                    COMMENT 'Class FK2 -> Bills(id)',

    CONSTRAINT pk_student_bills             PRIMARY KEY (id),
    CONSTRAINT uq_student_bills_student_bill UNIQUE (student_id, bill_id),
    CONSTRAINT fk_student_bills_student      FOREIGN KEY (student_id) REFERENCES students (student_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_student_bills_bill         FOREIGN KEY (bill_id) REFERENCES bills (id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Student_Bills (UML class: Student_Bills) - Students<->Bills join';

-- =============================================================================
--  Class: Student_Payment             Table: student_payment
--  One row per payment transaction/installment. Both FKs of the class diagram
--  are kept: who paid (student_id) and for what (bill_id). Financial records
--  are never silently deleted (RESTRICT), unlike the join table above.
-- =============================================================================
CREATE TABLE student_payment (
    id           VARCHAR(20)   NOT NULL                  COMMENT 'PK - class attr: id',
    student_id   VARCHAR(20)   NOT NULL                  COMMENT 'Class FK1 -> Students(student_id)',
    bill_id      VARCHAR(20)   NOT NULL                  COMMENT 'Class FK2 -> Bills(id)',
    description  VARCHAR(255)  NULL                      COMMENT 'Class attr: description (e.g. installment 1)',
    amount       DECIMAL(10,2) NOT NULL                  COMMENT 'Class attr: amount (paid in this transaction)',
    payment_date DATETIME      NOT NULL                  COMMENT 'Class attr: payment_date',

    CONSTRAINT pk_student_payment          PRIMARY KEY (id),
    CONSTRAINT fk_student_payment_student  FOREIGN KEY (student_id) REFERENCES students (student_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_student_payment_bill     FOREIGN KEY (bill_id) REFERENCES bills (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_payment_amount          CHECK (amount > 0),
    INDEX idx_student_payment_student_bill (student_id, bill_id),
    INDEX idx_student_payment_date (payment_date)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Student_Payment (UML class: Student_Payment) - payment installments';
