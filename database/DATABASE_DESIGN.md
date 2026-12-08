# Database Design — Student View Bill History

Database design for the **Student View Bill History** feature of the *Academic-ERP*, derived from the UML class diagram (`ESD_Project_UML.jpg`). The backend stores this data in **MySQL** (schema: `studentDB`) and accesses it through **Spring Data JPA** entities and repositories.

---

## 1. Scope

Only the classes required by *Student View Bill History* are implemented:

| UML Class | Status |
|---|---|
| `Students` | ✅ Implemented → table `students` |
| `Bills` | ✅ Implemented → table `bills` |
| `Student_Bills` | ✅ Implemented → table `student_bills` |
| `Student_Payment` | ✅ Implemented → table `student_payment` |
| *(application-specific)* | ✅ `app_users` — Google OAuth accounts + RBAC role (not in the class diagram) |
| `Domains`, `Specialisation`, `Placement` | ⏳ Out of scope — referenced columns on `students` are created without constraints (planned FKs in `alter_bill_history.sql`) |
| All other classes (Courses, Hostel, Alumni, Employees, Organisations, …) | ❌ Not required by this feature |

---

## 2. Class Diagram → Database Mapping

### 2.1 Class → Table mapping

| UML Class (Academic-ERP) | MySQL Table | Row meaning |
|---|---|---|
| `Students` | `students` | One enrolled student |
| `Bills` | `bills` | One fee bill raised by the university |
| `Student_Bills` | `student_bills` | Join entity: a bill **issued to** a student (resolves the M:N association) |
| `Student_Payment` | `student_payment` | One payment transaction / installment by a student against a bill |
| *(app table, added by `alter_oauth_rbac.sql`)* | `app_users` | Google account allowed to sign in, with its RBAC role |

### 2.2 Attribute mapping

**`Students` → `students`**

| UML attribute | Column | Type | Constraints |
|---|---|---|---|
| `student_id` (PK) | `student_id` | `VARCHAR(20)` | PK (natural key, e.g. `STU001`) |
| `roll_number` | `roll_number` | `VARCHAR(20)` | `NOT NULL`, `UNIQUE` |
| `first_name` | `first_name` | `VARCHAR(50)` | `NOT NULL` |
| `last_name` | `last_name` | `VARCHAR(50)` | `NOT NULL` |
| `email` | `email` | `VARCHAR(100)` | `NOT NULL`, `UNIQUE` |
| `photograph_path` | `photograph_path` | `VARCHAR(255)` | nullable |
| `cgpa` | `cgpa` | `DECIMAL(4,2)` | `CHECK (0–10)` |
| `total_credits` | `total_credits` | `INT` | nullable |
| `graduation_year` | `graduation_year` | `INT` | `CHECK (1900–2100)` |
| → `domain` (FK) | `domain` | `VARCHAR(20)` | FK to `Domains` — *constraint pending* |
| → `specialisation` (FK) | `specialisation` | `VARCHAR(20)` | FK to `Specialisation` — *constraint pending* |
| → `placement_id` (FK) | `placement_id` | `VARCHAR(20)` | FK to `Placement` — *constraint pending* |

**`Bills` → `bills`**

| UML attribute | Column | Type | Constraints |
|---|---|---|---|
| `id` (PK) | `id` | `VARCHAR(20)` | PK (e.g. `BILL001`) |
| `description` | `description` | `VARCHAR(255)` | `NOT NULL` |
| `amount` | `amount` | `DECIMAL(10,2)` | `NOT NULL`, `CHECK (>= 0)` |
| `bill_date` | `bill_date` | `DATE` | nullable |
| `deadline` | `deadline` | `DATE` | indexed (due-date queries) |

**`Student_Bills` → `student_bills`**

| UML attribute | Column | Type | Constraints |
|---|---|---|---|
| `id` (PK) | `id` | `BIGINT AUTO_INCREMENT` | PK (surrogate) |
| `student_id` (FK1) | `student_id` | `VARCHAR(20)` | FK → `students(student_id)`, `ON DELETE CASCADE` |
| `bill_id` (FK2) | `bill_id` | `VARCHAR(20)` | FK → `bills(id)`, `ON DELETE CASCADE` |
| — | *(unique)* | | `UNIQUE (student_id, bill_id)` — a bill is issued to a student at most once |

**`Student_Payment` → `student_payment`**

| UML attribute | Column | Type | Constraints |
|---|---|---|---|
| `id` (PK) | `id` | `VARCHAR(20)` | PK (e.g. `PAY001`) |
| `student_id` (FK1) | `student_id` | `VARCHAR(20)` | FK → `students(student_id)`, `ON DELETE RESTRICT` |
| `bill_id` (FK2) | `bill_id` | `VARCHAR(20)` | FK → `bills(id)`, `ON DELETE RESTRICT` |
| `description` | `description` | `VARCHAR(255)` | e.g. *“Hostel fee installment 1”* |
| `amount` | `amount` | `DECIMAL(10,2)` | `NOT NULL`, `CHECK (> 0)` |
| `payment_date` | `payment_date` | `DATETIME` | `NOT NULL`, indexed |

**`app_users` (Google OAuth + RBAC, not in class diagram) → `app_users`**

| Column | Type | Constraints / purpose |
|---|---|---|
| `email` | `VARCHAR(100)` | PK - Google account email, e.g. `shaileshunivpg@gmail.com` |
| `full_name` | `VARCHAR(100)` | Name from the Google profile |
| `role` | `VARCHAR(20)` | `CHECK (role IN ('ADMIN','USER'))` - RBAC role from the email whitelist |
| `token_epoch` | `INT` | `DEFAULT 0` - admin increments it to ban every access token issued so far |
| `picture_url` | `VARCHAR(500)` | Google profile picture |
| `last_login_at` | `DATETIME` | Last successful Google login |
| `created_at` | `DATETIME` | Row creation time (`DEFAULT CURRENT_TIMESTAMP`) |

### 2.3 Association mapping

| UML association | Implementation |
|---|---|
| `Students` M:N `Bills` | Resolved by the `Student_Bills` join table (exactly as drawn in the class diagram) |
| `Students` 1:N `Student_Payment` | FK `student_payment.student_id` |
| `Bills` 1:N `Student_Payment` | FK `student_payment.bill_id` — a payment targets exactly one bill |
| `Students` → `Domains` / `Specialisation` / `Placement` | Columns reserved on `students`; FK constraints deferred until those modules exist |
| `app_users.email` ↔ `students.email` | Logical link (no FK): the Google account owns the student record whose bill history it may view |

### 2.4 Conceptual class diagram

The diagram below covers only the UML classes required by *Student View Bill History*
(`Students`, `Bills`, `Student_Bills`, `Student_Payment`); the application-specific
`app_users` table is shown dashed. Rendered from `class_diagram.dot`.

![Conceptual class diagram for Student View Bill History](class_diagram.png)

Equivalent ER notation (Mermaid source):

```mermaid
erDiagram
    STUDENTS ||--o{ STUDENT_BILLS : "is issued"
    BILLS    ||--o{ STUDENT_BILLS : "issued to"
    STUDENTS ||--o{ STUDENT_PAYMENT : "makes"
    BILLS    ||--o{ STUDENT_PAYMENT : "paid via"
    APP_USERS ||..o{ STUDENTS : "owns (email match, no FK)"

    STUDENTS {
        varchar student_id PK
        varchar roll_number UK
        varchar first_name
        varchar last_name
        varchar email UK
        varchar photograph_path
        decimal cgpa
        int total_credits
        int graduation_year
        varchar domain "FK -> Domains (pending)"
        varchar specialisation "FK -> Specialisation (pending)"
        varchar placement_id "FK -> Placement (pending)"
    }
    BILLS {
        varchar id PK
        varchar description
        decimal amount
        date bill_date
        date deadline
    }
    STUDENT_BILLS {
        bigint id PK
        varchar student_id FK
        varchar bill_id FK
    }
    STUDENT_PAYMENT {
        varchar id PK
        varchar student_id FK
        varchar bill_id FK
        varchar description
        decimal amount
        datetime payment_date
        varchar payment_mode
        varchar transaction_id
        varchar receipt_number UK
    }
    APP_USERS {
        varchar email PK
        varchar full_name
        varchar role "ADMIN | USER"
        int token_epoch
        varchar picture_url
        datetime last_login_at
        datetime created_at
    }
```

---

## 3. Design Decisions

### 3.1 Derived attributes are not stored
The UI shows `paidAmount`, `dueAmount` and a `status` (`DUE` / `PARTIALLY_PAID` / `PAID`), but these are **computed at read time** in `DataService` from the `student_payment` rows:

```
paid   = SUM(student_payment.amount)  for (student_id, bill_id)
due    = bills.amount - paid
status = paid = 0 -> DUE | due <= 0 -> PAID | otherwise -> PARTIALLY_PAID
```

Storing them would duplicate state and risk inconsistency — the class diagram (correctly) does not model them either.

### 3.2 Application-driven evolution lives in the alter scripts
The class diagram has no receipt metadata or OAuth/session data; those additions are documented in dedicated alter scripts rather than merged into the class-diagram schema:

| Addition | Table | Script | Reason |
|---|---|---|---|
| `payment_mode`, `transaction_id`, `receipt_number` (+ unique) | `student_payment` | `alter_bill_history.sql` | PDF receipt content, installment display |
| `email`, `full_name`, `role`, `token_epoch`, … | `app_users` | `alter_oauth_rbac.sql`, `alter_token_epoch.sql` | Google OAuth login, RBAC, token banning |
| *(removed)* `username`, `password` | `students` | `alter_remove_legacy_login.sql` | Auth is Google OAuth only — no credentials stored locally |

### 3.3 Token banning (admin console)
- Each access JWT carries an `epoch` claim copied from `app_users.token_epoch` at issue time.
- **Revoke all sessions** for a user increments that epoch; every previously issued JWT now fails validation (stateless revocation) and all refresh tokens are revoked.
- **Ban a specific token** adds its `jti` to `jwt_blacklist`, so only that token is rejected.
- Both actions are ADMIN-only (`/api/admin/**` requires `ROLE_ADMIN`) and exposed in the admin dashboard.

### 3.4 Delete semantics
- `student_bills` (pure assignment rows): `ON DELETE CASCADE`.
- `student_payment` (financial records): `ON DELETE RESTRICT` — payments are never silently deleted.

### 3.5 Keys
Natural keys (`STU001`, `BILL001`, `PAY001`) match the seeded demo data and the API contract. For a multi-node production system, surrogate `BIGINT AUTO_INCREMENT` PKs (as used for the `student_bills` join) would be the preferred evolution.

---

## 4. JPA Entity & Repository Mapping

| Table | Entity (`com.student.billhistory.entity`) | Repository (`com.student.billhistory.repository`) |
|---|---|---|
| `students` | `Student` | `StudentRepository` — `findByEmail()` |
| `bills` | `Bill` | `BillRepository` |
| `student_bills` | `StudentBill` | `StudentBillRepository` — `findAllForStudent()` (JOIN FETCH), `findFirstByBill_IdOrderByIdAsc()` |
| `student_payment` | `StudentPayment` | `StudentPaymentRepository` — `findAllForBill()`, `findAllForStudentAndBill()` |
| `app_users` | `AppUser` | `AppUserRepository` (id = email, `incrementTokenEpoch()`), `JwtTokenProvider` (epoch claim + blacklist) |

Old in-memory model classes were replaced: `model.*` → **`entity.*`** (JPA) + **`dto.*`** (`StudentDTO`, `BillDTO`, `PaymentDTO`, `AuthRequest`, `AuthResponse`). DTOs keep the exact JSON contract the React frontend expects — derived fields (`totalAmount`, `paidAmount`, `dueAmount`, `status`, `dueDate`) are filled by `DataService`.

Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`: the schema is owned by the SQL scripts, Hibernate only checks that entities match.

---

## 5. Scripts & Execution Order

All scripts live in `database/`:

| Order | Script | Purpose |
|---|---|---|
| 1 | `create_bill_history.sql` | Creates `studentDB` + the 4 tables **per the class diagram** (keys, FKs, CHECKs, indexes) |
| 2 | `alter_bill_history.sql` | Receipt metadata columns, extra indexes, planned FKs |
| 3 | `alter_remove_legacy_login.sql` | Drop legacy `username`/`password` from `students` (idempotent) |
| 4 | `insert_bill_history.sql` | Seed data (student **Shailesh K S** / `STU001`, 4 bills, 4 links, 5 payments) |
| 5 | `alter_oauth_rbac.sql` | Create `app_users` (Google OAuth accounts + RBAC role) |
| 6 | `insert_oauth_rbac.sql` | Seed the ADMIN and USER Google accounts; link the USER email to `STU001` |
| 7 | `alter_jwt_blacklist.sql`, `alter_refresh_token.sql` | Token blacklist and refresh-token tables |
| 8 | `alter_token_epoch.sql` | Add `app_users.token_epoch` for admin token revocation (idempotent) |

A single `database/init_database.sql` sources all of them in order, or run them individually:

```bash
mysql -u root -p < database/init_database.sql
```

### 5.1 Google OAuth / RBAC design notes

- Login is via **Google OAuth 2.0** (`/oauth2/authorization/google`) with stateless JWTs. The success handler returns an access token + refresh token in the SPA URL fragment; the SPA stores them and sends `Authorization: Bearer <token>` on API calls. Both OIDC and plain OAuth2 user services enforce the same allow-list and use the Google email as the principal name.
- `app.security.admin-emails` / `app.security.user-emails` in `application.properties` are the role allow-lists:
  - `shaileshuniv@gmail.com` → `ADMIN` (can view all students' bills via `/api/admin/**`)
  - `shaileshunivpg@gmail.com` → `USER` (can only view bills of the student record with the same email)
- The role is re-derived and persisted in `app_users` on every login; other Google accounts are rejected with a clean redirect (`?error=not_authorized`).
- The USER's student record is found by `students.email = app_users.email` — the demo seed links `STU001` to the USER account.

After seeding, the demo data matches the README exactly:

| Bill | Total | Paid | Due | Derived status |
|---|---|---|---|---|
| `BILL001` Semester 3 Tuition Fee | 50,000 | 0 | 50,000 | `DUE` |
| `BILL002` Hostel Fee 2024-25 | 30,000 | 18,000 | 12,000 | `PARTIALLY_PAID` |
| `BILL003` Semester 2 Exam Fee | 5,000 | 5,000 | 0 | `PAID` |
| `BILL004` Library Fine | 500 | 500 | 0 | `PAID` |

**Login:** Google OAuth only — `shaileshuniv@gmail.com` (ADMIN) and
`shaileshunivpg@gmail.com` (USER). No local credentials exist: the legacy
`students.username` / `students.password` columns were dropped by
`alter_remove_legacy_login.sql`. The seeded student is **Shailesh K S** (`STU001`),
owned by the USER account via `students.email`.

---

## 6. Appendix: Implementation SQL (representative excerpts)

The complete, versioned scripts are in `database/*.sql`. The core DDL is shown
here so this PDF is self-contained.

### 6.1 `create_bill_history.sql` — tables from the class diagram

```sql
CREATE DATABASE IF NOT EXISTS studentDB
    DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE studentDB;

CREATE TABLE students (
    student_id      VARCHAR(20)   NOT NULL,
    roll_number     VARCHAR(20)   NOT NULL,
    first_name      VARCHAR(50)   NOT NULL,
    last_name       VARCHAR(50)   NOT NULL,
    email           VARCHAR(100)  NOT NULL,
    photograph_path VARCHAR(255)  NULL,
    cgpa            DECIMAL(4,2)  NULL,
    total_credits   INT           NULL,
    graduation_year INT           NULL,
    domain          VARCHAR(20)   NULL,          -- FK to Domains (pending)
    specialisation  VARCHAR(20)   NULL,          -- FK to Specialisation (pending)
    placement_id    VARCHAR(20)   NULL,          -- FK to Placement (pending)
    CONSTRAINT pk_students             PRIMARY KEY (student_id),
    CONSTRAINT uq_students_roll_number UNIQUE (roll_number),
    CONSTRAINT uq_students_email       UNIQUE (email),
    CONSTRAINT chk_students_cgpa       CHECK (cgpa IS NULL OR (cgpa >= 0 AND cgpa <= 10)),
    CONSTRAINT chk_students_grad_year  CHECK (graduation_year IS NULL OR (graduation_year BETWEEN 1900 AND 2100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bills (
    id          VARCHAR(20)   NOT NULL,
    description VARCHAR(255)  NOT NULL,
    amount      DECIMAL(10,2) NOT NULL,
    bill_date   DATE          NULL,
    deadline    DATE          NULL,
    CONSTRAINT pk_bills PRIMARY KEY (id),
    CONSTRAINT chk_bills_amount CHECK (amount >= 0),
    INDEX idx_bills_deadline (deadline)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE student_bills (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    student_id VARCHAR(20) NOT NULL,
    bill_id    VARCHAR(20) NOT NULL,
    CONSTRAINT pk_student_bills PRIMARY KEY (id),
    CONSTRAINT uq_student_bills_student_bill UNIQUE (student_id, bill_id),
    CONSTRAINT fk_student_bills_student FOREIGN KEY (student_id) REFERENCES students(student_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_student_bills_bill FOREIGN KEY (bill_id) REFERENCES bills(id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE student_payment (
    id           VARCHAR(20)   NOT NULL,
    student_id   VARCHAR(20)   NOT NULL,
    bill_id      VARCHAR(20)   NOT NULL,
    description  VARCHAR(255)  NULL,
    amount       DECIMAL(10,2) NOT NULL,
    payment_date DATETIME      NOT NULL,
    CONSTRAINT pk_student_payment PRIMARY KEY (id),
    CONSTRAINT fk_student_payment_student FOREIGN KEY (student_id) REFERENCES students(student_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_student_payment_bill FOREIGN KEY (bill_id) REFERENCES bills(id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    INDEX idx_student_payment_student_bill (student_id, bill_id),
    INDEX idx_student_payment_date (payment_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

### 6.2 `alter_*.sql` — application-driven evolution

```sql
-- alter_bill_history.sql: receipt metadata (+ UNIQUE receipt_number)
ALTER TABLE student_payment
    ADD COLUMN payment_mode   VARCHAR(30) COMMENT 'Online/Card/UPI/Cash' AFTER payment_date,
    ADD COLUMN transaction_id VARCHAR(64) AFTER payment_mode,
    ADD COLUMN receipt_number VARCHAR(20) AFTER transaction_id;
ALTER TABLE student_payment
    ADD CONSTRAINT uq_student_payment_receipt_number UNIQUE (receipt_number);

-- alter_oauth_rbac.sql: Google OAuth users + RBAC (token_epoch added by alter_token_epoch.sql)
CREATE TABLE app_users (
    email         VARCHAR(100) NOT NULL,
    full_name     VARCHAR(100) NULL,
    role          VARCHAR(20)  NOT NULL,
    token_epoch   INT          NOT NULL DEFAULT 0,
    picture_url   VARCHAR(500) NULL,
    last_login_at DATETIME     NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_app_users PRIMARY KEY (email),
    CONSTRAINT chk_app_users_role CHECK (role IN ('ADMIN','USER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- alter_token_epoch.sql: idempotent session-revocation column
-- ALTER TABLE app_users ADD COLUMN token_epoch INT NOT NULL DEFAULT 0 AFTER role;

-- alter_remove_legacy_login.sql: auth is OAuth only
-- ALTER TABLE students DROP COLUMN username, DROP COLUMN password;
```

### 6.3 `insert_*.sql` — seed data (excerpt)

```sql
INSERT INTO students (student_id, roll_number, first_name, last_name, email,
                      photograph_path, cgpa, total_credits, graduation_year,
                      domain, specialisation, placement_id)
VALUES ('STU001', '22Z201', 'Shailesh', 'K S', 'shaileshunivpg@gmail.com',
        NULL, 8.75, 42, 2026, 'CSE', NULL, NULL);

INSERT INTO bills (id, description, amount, bill_date, deadline) VALUES
    ('BILL001', 'Semester 3 Tuition Fee', 50000.00, '2024-07-01', '2024-12-15'),
    ('BILL002', 'Hostel Fee - Academic Year 2024-25', 30000.00, '2024-08-01', '2024-11-30'),
    ('BILL003', 'Semester 2 Exam Fee', 5000.00, '2024-04-01', '2024-05-15'),
    ('BILL004', 'Library Fine - Late Return', 500.00, '2024-03-01', '2024-03-10');

INSERT INTO app_users (email, full_name, role, picture_url, last_login_at)
VALUES ('shaileshuniv@gmail.com', 'Shailesh K S', 'ADMIN', NULL, NULL),
       ('shaileshunivpg@gmail.com', 'Shailesh K S', 'USER', NULL, NULL);
```
