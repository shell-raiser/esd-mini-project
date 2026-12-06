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

### 2.4 ER diagram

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
        varchar username UK
        varchar password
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

### 3.2 Application-driven evolution lives in the alter script
The class diagram has no credentials or receipt metadata, but the app has a login and a PDF receipt. These additions are **not** silently merged into the class-diagram schema — they are documented and applied by `alter_bill_history.sql`:

| Addition | Table | Reason |
|---|---|---|
| `username`, `password` (+ unique) | `students` | `/api/auth/login` flow |
| `payment_mode`, `transaction_id`, `receipt_number` (+ unique) | `student_payment` | PDF receipt content, installment display |

### 3.3 Delete semantics
- `student_bills` (pure assignment rows): `ON DELETE CASCADE`.
- `student_payment` (financial records): `ON DELETE RESTRICT` — payments are never silently deleted.

### 3.4 Keys
Natural keys (`STU001`, `BILL001`, `PAY001`) match the seeded demo data and the API contract. For a multi-node production system, surrogate `BIGINT AUTO_INCREMENT` PKs (as used for the `student_bills` join) would be the preferred evolution.

---

## 4. JPA Entity & Repository Mapping

| Table | Entity (`com.student.billhistory.entity`) | Repository (`com.student.billhistory.repository`) |
|---|---|---|
| `students` | `Student` | `StudentRepository` — `findByUsername()` |
| `bills` | `Bill` | `BillRepository` |
| `student_bills` | `StudentBill` | `StudentBillRepository` — `findAllForStudent()` (JOIN FETCH), `findFirstByBill_IdOrderByIdAsc()` |
| `student_payment` | `StudentPayment` | `StudentPaymentRepository` — `findAllForBill()`, `findAllForStudentAndBill()` |
| `app_users` | `AppUser` | `AppUserRepository` (id = email) |

Old in-memory model classes were replaced: `model.*` → **`entity.*`** (JPA) + **`dto.*`** (`StudentDTO`, `BillDTO`, `PaymentDTO`, `AuthRequest`, `AuthResponse`). DTOs keep the exact JSON contract the React frontend expects — derived fields (`totalAmount`, `paidAmount`, `dueAmount`, `status`, `dueDate`) are filled by `DataService`.

Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`: the schema is owned by the SQL scripts, Hibernate only checks that entities match.

---

## 5. Scripts & Execution Order

All scripts live in `database/`:

| Order | Script | Purpose |
|---|---|---|
| 1 | `create_bill_history.sql` | Creates `studentDB` + the 4 tables **per the class diagram** (keys, FKs, CHECKs, indexes) |
| 2 | `alter_bill_history.sql` | Additive, app-driven evolution (login + receipt columns, extra indexes, planned FKs) |
| 3 | `insert_bill_history.sql` | Seed data (1 student, 4 bills, 4 issued-bill links, 5 payments) |
| 4 | `alter_oauth_rbac.sql` | Create `app_users` (Google OAuth accounts + RBAC role) |
| 5 | `insert_oauth_rbac.sql` | Seed the ADMIN and USER Google accounts; link the USER email to `STU001` |

```bash
mysql -u root -p < database/create_bill_history.sql
mysql -u root -p < database/alter_bill_history.sql
mysql -u root -p < database/insert_bill_history.sql
mysql -u root -p < database/alter_oauth_rbac.sql    # new: OAuth/RBAC
mysql -u root -p < database/insert_oauth_rbac.sql   # new: two demo accounts
```

### 5.1 Google OAuth / RBAC design notes

- Login is via **Google OAuth 2.0** (`/oauth2/authorization/google`); Spring Security keeps a server-side session, and the SPA calls `/api/auth/me` with its cookie.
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
`shaileshunivpg@gmail.com` (USER). The `students.username` / `students.password`
columns are legacy schema from the original app; they are kept only because the
columns are `NOT NULL` in the seeded sample and are no longer used for login.
