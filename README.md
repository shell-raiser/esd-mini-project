# Student Bill History - Spring Boot + ReactJS

A minimal implementation of the "Student View Bill History" feature with:
- Spring Boot backend (Java 21, Maven)
- ReactJS frontend (Vite, React 18)
- MySQL persistence (Spring Data JPA) - schema per the Academic-ERP class diagram
- **Google OAuth 2.0 login with RBAC** (Admin / Normal User roles, separate Google accounts)
- View due bills and paid bills (users see only their own bills; admins can inspect any student)
- Installment payments display with totals
- PDF receipt download
- Uniform JSON error handling for non-happy paths (401/403/404/400 instead of 500)

## Project Structure

```
bill-history-project/
├── backend/                 # Spring Boot application
│   ├── src/main/java/com/student/billhistory/
│   │   ├── BillHistoryApplication.java
│   │   ├── controller/
│   │   │   ├── AdminBillController.java   # ADMIN-only overview endpoints
│   │   │   ├── AuthController.java        # /api/auth/me, /api/auth/logout
│   │   │   └── BillController.java        # RBAC-scoped bill endpoints
│   │   ├── security/           # Google OAuth2 login + RBAC
│   │   │   ├── AppUserService.java
│   │   │   ├── CustomOAuth2UserService.java
│   │   │   ├── OAuthLoginSuccessHandler.java
│   │   │   ├── OAuthLoginFailureHandler.java
│   │   │   └── SecurityConfig.java
│   │   ├── exception/
│   │   │   └── GlobalExceptionHandler.java
│   │   ├── dto/                # API views (JSON contract for the frontend)
│   │   │   ├── AdminStudentDTO.java
│   │   │   ├── ApiError.java
│   │   │   ├── AuthMeResponse.java
│   │   │   ├── BillDTO.java
│   │   │   ├── PaymentDTO.java
│   │   │   └── StudentDTO.java
│   │   ├── entity/             # JPA entities mapped to the class diagram
│   │   │   ├── AppUser.java
│   │   │   ├── Bill.java
│   │   │   ├── Student.java
│   │   │   ├── StudentBill.java
│   │   │   └── StudentPayment.java
│   │   ├── repository/         # Spring Data JPA repositories
│   │   │   ├── AppUserRepository.java
│   │   │   ├── BillRepository.java
│   │   │   ├── StudentBillRepository.java
│   │   │   ├── StudentPaymentRepository.java
│   │   │   └── StudentRepository.java
│   │   └── service/
│   │       ├── DataService.java
│   │       └── ReceiptService.java
│   └── pom.xml
├── database/                # DB design doc + versioned SQL scripts
│   ├── DATABASE_DESIGN.md / Database_Design.pdf
│   ├── init_database.sql   # runs all migrations + seeds in order
│   ├── create_bill_history.sql
│   ├── alter_bill_history.sql
│   ├── alter_remove_legacy_login.sql   # drop username/password
│   ├── insert_bill_history.sql
│   ├── alter_oauth_rbac.sql
│   ├── insert_oauth_rbac.sql
│   ├── alter_jwt_blacklist.sql
│   ├── alter_refresh_token.sql
│   └── alter_token_epoch.sql
└── frontend/                # React + Vite application
    ├── src/
    │   ├── components/
    │   │   ├── Login.jsx
    │   │   └── BillHistory.jsx
    │   ├── App.jsx
    │   ├── App.css
    │   ├── index.css
    │   └── main.jsx
    ├── package.json
    └── vite.config.js
```

## Database Setup

The MySQL schema is owned by versioned SQL scripts (never auto-generated):

```bash
mysql -u root -p < database/init_database.sql   # all migrations + seeds, in order
```

This creates the class-diagram tables, adds receipt metadata, **drops the legacy
username/password columns**, seeds student **Shailesh K S** and the bills, creates
`app_users` (with `token_epoch`), JWT blacklist/refresh-token tables, and the two
Google accounts. Individual scripts are also kept for step-by-step migrations.

Connection settings live in `backend/src/main/resources/application.properties`
(database `studentDB`). Hibernate runs with `ddl-auto=validate`. See
[database/DATABASE_DESIGN.md](database/DATABASE_DESIGN.md) for the full
class-diagram-to-table mapping.

## Features

1. **Google OAuth Login**: separate Google accounts for Admin and Normal User (RBAC)
2. **View All Bills**: Tabbed view for All, Due, and Paid bills (USER: own bills only; ADMIN: all students)
3. **Bill Details**: Shows description, due date, total/paid/due amounts
4. **Installment Payments**: Displays each payment with receipt number, date, amount, mode, transaction ID
5. **Payment Totals**: Shows total paid amount for bills with multiple installments
6. **PDF Receipt Download**: Generates professional fee receipt PDF using iText
7. **Error handling**: 401/403/404/400 JSON responses for expected failures, no stack traces

## Demo Accounts (Google OAuth)

| Role | Google email | What it can see |
|---|---|---|
| **ADMIN** | `shaileshuniv@gmail.com` | All students' bills (`/api/admin/**`), student picker in the UI |
| **USER** | `shaileshunivpg@gmail.com` | Only `STU001` bills (linked via `students.email`) |

Only these two emails are allowed. Any other Google account is rejected with
`?error=not_authorized` on the login page. Role mapping is configured via
`app.security.admin-emails` / `app.security.user-emails` in `application.properties`.

## Google Cloud Console setup (one-time, free)

The gcloud CLI is configured with project **`sdpproj-e2ab1`** (`sdpproj`). The old
`gcloud iap oauth-*` commands are deprecated/shut down (Mar 2026) and only supported
workspace accounts, so create the OAuth client in the Console UI:

1. Open <https://console.cloud.google.com/apis/credentials?project=sdpproj-e2ab1>.
2. Configure the **OAuth consent screen** (Google Auth Platform → Branding):
   - User type: **External**; app name e.g. `ESD Bill History`; support email = your account.
   - Under **Audience → Test users**, add **both** `shaileshuniv@gmail.com` and
     `shaileshunivpg@gmail.com` (while the app is in *Testing*, only test users can log in — exactly what we want).
3. **Credentials → Create credentials → OAuth client ID → Web application**:
   - Authorized redirect URI: `http://localhost:8080/login/oauth2/code/google`
   - Copy the **Client ID** and **Client secret**.
4. Put them in the *git-ignored* local file `backend/src/main/resources/application.properties`
   (or export `GOOGLE_OAUTH_CLIENT_ID` / `GOOGLE_OAUTH_CLIENT_SECRET` env vars):
   ```properties
   spring.security.oauth2.client.registration.google.client-id=<your client ID>
   spring.security.oauth2.client.registration.google.client-secret=<your client secret>
   ```
5. Restart the backend, open <http://localhost:5173>, click **Sign in with Google**,
   and log in with each demo account in turn.

**Cost**: OAuth consent screen + OAuth client IDs are free. No IAP, load balancer,
or other billable gcloud resource is used. `gcloud services enable` is not needed.

## Sample Data

The seeded student is **Shailesh K S** (`STU001`), owned by the Normal User Google
account via `students.email`. There are no local usernames/passwords — all login is
Google OAuth. The system includes 4 sample bills:
1. **BILL001** - Semester 3 Tuition Fee (₹50,000) - **DUE**
2. **BILL002** - Hostel Fee (₹30,000) - **PARTIALLY_PAID** (2 installments: ₹10,000 + ₹8,000)
3. **BILL003** - Semester 2 Exam Fee (₹5,000) - **PAID** (2 installments: ₹3,000 + ₹2,000)
4. **BILL004** - Library Fine (₹500) - **PAID** (1 payment)

## Running the Application

### Backend (Spring Boot)

```bash
cd backend
./run.sh                 # recommended: picks a Java 21 JDK automatically
# or: JAVA_HOME=/usr/lib/jvm/java-21-openjdk mvn spring-boot:run
```

> **Important:** the project uses Lombok 1.18.x, which does not work with the
> Java 27 JDK installed on this machine. A plain `mvn spring-boot:run` can
> appear to work using stale compiled classes but will fail after any clean
> rebuild. Always use `./run.sh` (or set `JAVA_HOME` to Java 21).

Backend runs on: `http://localhost:8080`

### Frontend (React + Vite)

```bash
cd frontend
npm install
npm run dev
```

Frontend runs on: `http://localhost:5173`

### Build for Production

```bash
# Backend
cd backend && mvn clean package -DskipTests

# Frontend
cd frontend && npm run build
```

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/auth/login` | Validate access/refresh tokens received from the OAuth redirect |
| POST | `/api/auth/refresh` | Rotate a refresh token and get a new access token |
| GET | `/api/auth/me` | Current JWT user: email, name, role, linked studentId |
| POST | `/api/auth/logout` | Blacklist the current access token and revoke its refresh token |
| GET | `/oauth2/authorization/google` | Start the Google OAuth login flow (server root, not `/api`) |
| GET | `/api/bills/me` | Logged-in user's bills (ADMIN: optional `?studentId=`) |
| GET | `/api/bills/me/due` / `/api/bills/me/paid` | Due / paid bills of the logged-in user |
| GET | `/api/bills/{billId}` | Get bill by ID (USER: own bills only) |
| GET | `/api/bills/{billId}/payments` | Get payments for a bill |
| GET | `/api/bills/{billId}/receipt` | Download PDF receipt |
| GET | `/api/admin/students` | **ADMIN only**: student picker data |
| GET | `/api/admin/bills?studentId=` | **ADMIN only**: all bills, optionally filtered |
| GET | `/api/admin/users` | **ADMIN only**: app users + roles + token epochs |
| POST | `/api/admin/revoke/{email}` | **ADMIN only**: ban all tokens of a user (epoch bump + refresh revoke) |
| POST | `/api/admin/tokens/blacklist` | **ADMIN only**: ban one specific JWT (`{"token":"..."}`) |

The ADMIN dashboard shows a **Session management** panel with these actions.
"Revoke all tokens" bumps `app_users.token_epoch`; "Ban token" adds a specific
JWT's `jti` to `jwt_blacklist`. Both take effect on the next API call.

All `/api/**` calls require a Bearer token except the auth endpoints;
unauthenticated XHR gets a JSON 401 and a normal user hitting `/api/admin/**` gets a JSON 403.

## Where to change things (for the viva)

| I want to change... | Edit |
|---|---|
| Roles / which Google emails may log in | `app.security.admin-emails`, `app.security.user-emails` in `application.properties`; `AppUserService`; `database/insert_oauth_rbac.sql` |
| Which bills a user may see | `BillController.resolveTargetStudentId()` / `requireBillAccess()`; `student_bills` seed rows |
| The class-diagram schema | `database/create_bill_history.sql` + JPA entities in `backend/.../entity/` |
| Derived bill status / totals | `DataService.toBillDto()` and `deriveStatus()` |
| Login/redirect UI | `frontend/src/components/Login.jsx`, `App.jsx` (and `app.oauth.frontend-url` in properties) |
| Error responses | `exception/GlobalExceptionHandler.java`, security entry-point/denied handlers in `SecurityConfig` |

## Tech Stack

- **Backend**: Spring Boot 3.2.5, Java 21, Maven, Spring Data JPA (MySQL 8/9), Spring Security + OAuth2 Client, iText 5.5.13 (PDF generation), Lombok
- **Frontend**: React 18, Vite 5, Axios (session cookies via `withCredentials`)

## License

MIT