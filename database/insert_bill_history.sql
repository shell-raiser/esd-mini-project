-- =============================================================================
--  Project   : Student View Bill History (ESD Mini Project)
--  Script    : insert_bill_history.sql
--  Purpose   : Seed reference data replicating the original in-memory demo data
--              (STU001 / student1) so the frontend demo behaves identically.
--
--  Prereq    : create_bill_history.sql + alter_bill_history.sql executed first
--              (this file needs the username/password and receipt columns).
--
--  Seeded outcomes (must match README "Sample Data"):
--    BILL001  Semester 3 Tuition Fee   50,000  -> DUE             (no payments)
--    BILL002  Hostel Fee 2024-25       30,000  -> PARTIALLY_PAID  (10,000 + 8,000)
--    BILL003  Semester 2 Exam Fee       5,000  -> PAID            (3,000 + 2,000)
--    BILL004  Library Fine                500  -> PAID            (500)
-- =============================================================================

USE studentDB;

START TRANSACTION;

-- -----------------------------------------------------------------------------
-- Students (username/password are legacy fixture columns from the original app;
-- login is now Google OAuth via app_users - see insert_oauth_rbac.sql)
-- -----------------------------------------------------------------------------
INSERT INTO students (
    student_id, roll_number, first_name, last_name, email, photograph_path,
    cgpa, total_credits, graduation_year, domain, specialisation, placement_id,
    username, password
) VALUES (
    'STU001', '22Z201', 'John', 'Doe', 'john.doe@university.edu', NULL,
    8.75, 42, 2026, 'CSE', NULL, NULL,
    'student1', 'password123'
);

-- -----------------------------------------------------------------------------
-- Bills (class: Bills)
-- -----------------------------------------------------------------------------
INSERT INTO bills (id, description, amount, bill_date, deadline) VALUES
    ('BILL001', 'Semester 3 Tuition Fee',             50000.00, '2024-07-01', '2024-12-15'),
    ('BILL002', 'Hostel Fee - Academic Year 2024-25', 30000.00, '2024-08-01', '2024-11-30'),
    ('BILL003', 'Semester 2 Exam Fee',                 5000.00, '2024-04-01', '2024-05-15'),
    ('BILL004', 'Library Fine - Late Return',           500.00, '2024-03-01', '2024-03-10');

-- -----------------------------------------------------------------------------
-- Student_Bills join (class: Student_Bills) - issues every bill to STU001
-- -----------------------------------------------------------------------------
INSERT INTO student_bills (student_id, bill_id) VALUES
    ('STU001', 'BILL001'),
    ('STU001', 'BILL002'),
    ('STU001', 'BILL003'),
    ('STU001', 'BILL004');

-- -----------------------------------------------------------------------------
-- Payments / installments (class: Student_Payment)
-- -----------------------------------------------------------------------------
INSERT INTO student_payment (
    id, student_id, bill_id, description, amount, payment_date,
    payment_mode, transaction_id, receipt_number
) VALUES
    ('PAY001', 'STU001', 'BILL002', 'Hostel fee installment 1',    10000.00, '2024-08-15 10:30:00', 'Online', 'TXN001', 'RCP001'),
    ('PAY002', 'STU001', 'BILL002', 'Hostel fee installment 2',     8000.00, '2024-09-20 14:45:00', 'Card',   'TXN002', 'RCP002'),
    ('PAY003', 'STU001', 'BILL003', 'Exam fee installment 1',       3000.00, '2024-04-10 09:15:00', 'UPI',    'TXN003', 'RCP003'),
    ('PAY004', 'STU001', 'BILL003', 'Exam fee installment 2',       2000.00, '2024-05-05 16:20:00', 'Cash',   'TXN004', 'RCP004'),
    ('PAY005', 'STU001', 'BILL004', 'Library fine - full payment',   500.00, '2024-03-05 11:00:00', 'Card',   'TXN005', 'RCP005');

COMMIT;

-- -----------------------------------------------------------------------------
-- Verification (optional): expected balances per bill
--   BILL001: paid     0.00 / due 50000.00 -> DUE
--   BILL002: paid 18000.00 / due 12000.00 -> PARTIALLY_PAID
--   BILL003: paid  5000.00 / due     0.00 -> PAID
--   BILL004: paid   500.00 / due     0.00 -> PAID
-- -----------------------------------------------------------------------------
SELECT  b.id,
        b.description,
        b.amount AS total,
        COALESCE(SUM(p.amount), 0.00) AS paid,
        b.amount - COALESCE(SUM(p.amount), 0.00) AS due
FROM bills b
LEFT JOIN student_payment p ON p.bill_id = b.id
GROUP BY b.id, b.description, b.amount
ORDER BY b.id;
