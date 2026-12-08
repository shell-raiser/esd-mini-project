#!/usr/bin/env python3
"""
Generate PROJECT_REPORT.docx for Student Bill History ESD Mini Project.
Uses python-docx and mermaid.ink API for diagrams.
"""
import os
import sys
import io
import requests
import base64
from docx import Document
from docx.shared import Inches, Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.oxml.ns import qn
from docx.oxml import OxmlElement

# ── Configuration ──────────────────────────────────────────────
REPO_URL = "https://github.com/shell-raiser/esd-mini-project"
BRANCH = "feature/jwt-authentication"
AUTHOR_NAME = "shailesh"
AUTHOR_EMAIL = "shaileshuniv@gmail.com"
OUTPUT_PATH = "PROJECT_REPORT.docx"

# ── Mermaid diagrams ───────────────────────────────────────────
ARCHITECTURE_MMD = """
graph TD
    subgraph Client["React Frontend (Vite + React 18)"]
        Login["Login.jsx<br/>Google OAuth → JWT extraction"]
        BillHistory["BillHistory.jsx<br/>Tabbed bill view, installments"]
        App["App.jsx<br/>Auth state, JWT storage, routing"]
    end

    subgraph Server["Spring Boot 3.2.5 (Java 21)"]
        SecurityConfig["SecurityConfig<br/>Stateless, JWT filter chain"]
        JwtFilter["JwtAuthenticationFilter<br/>Token validation + blacklist check"]
        JwtProvider["JwtTokenProvider<br/>HS256 sign/validate, refresh tokens"]
        AuthCtrl["AuthController<br/>/login, /refresh, /me, /logout, /admin/revoke"]
        BillCtrl["BillController<br/>/bills/me, /bills/{id}/receipt"]
        AdminCtrl["AdminController<br/>Student picker, all bills"]
        DataSvc["DataService<br/>Mock static bill/payment data"]
        ReceiptSvc["ReceiptService<br/>iText PDF generation"]
    end

    subgraph DB["MySQL 8.0 (shared across instances)"]
        Students["students"]
        Bills["bills"]
        Payments["student_payments"]
        AppUsers["app_users (OAuth + RBAC)"]
        Blacklist["jwt_blacklist (access token revocation)"]
        RefreshTokens["refresh_tokens (rotation)"]
    end

    Google["Google OAuth 2.0"] -->|"OAuth flow"| Login
    Login -->|"access + refresh tokens"| App
    App -->|"Bearer JWT"| JwtFilter
    JwtFilter -->|"validate + blacklist"| JwtProvider
    JwtProvider -->|"DB lookup"| Blacklist
    JwtProvider -->|"DB lookup"| RefreshTokens
    AuthCtrl --> JwtProvider
    BillCtrl --> DataSvc
    BillCtrl --> ReceiptSvc
    AdminCtrl --> DataSvc
    DataSvc --> Students
    DataSvc --> Bills
    DataSvc --> Payments
    AuthCtrl --> AppUsers
"""

ER_MMD = """
erDiagram
    students ||--o{ bills : "has"
    bills ||--o{ student_payments : "has"
    students {
        string student_id PK
        string roll_number UK
        string first_name
        string last_name
        string email UK
        string photograph_path
        decimal cgpa
        int total_credits
        int graduation_year
        string domain
        string specialisation
        string placement_id
        string username UK
        string password
    }
    bills {
        string bill_id PK
        string student_id FK
        string description
        decimal amount
        date due_date
        enum status
    }
    student_payments {
        string payment_id PK
        string bill_id FK
        decimal amount
        datetime payment_date
        string payment_mode
        string transaction_id
        string receipt_number UK
    }
    app_users {
        string email PK
        string full_name
        enum role
        string picture_url
        datetime last_login_at
        datetime created_at
    }
    jwt_blacklist {
        string jti PK
        string subject
        datetime expires_at
        string reason
        datetime blacklisted_at
    }
    refresh_tokens {
        string token_id PK
        string subject
        string token_hash
        datetime expires_at
        datetime created_at
        datetime last_used_at
        boolean revoked
        string replaced_by_token_id
        string user_agent
        string ip_address
    }
"""

AUTH_FLOW_MMD = """
sequenceDiagram
    participant User
    participant Frontend
    participant Backend
    participant Google
    participant DB

    User->>Frontend: Clicks "Login with Google"
    Frontend->>Google: Redirect to OAuth consent
    Google->>User: Consent screen
    User->>Google: Grants permission
    Google->>Backend: Callback /login/oauth2/code/google
    Backend->>Google: Exchange code for tokens
    Google->>Backend: ID token + access token
    Backend->>Backend: Extract email, name, picture
    Backend->>DB: Upsert app_users (role from allow-list)
    Backend->>Backend: Generate access JWT (60 min)
    Backend->>Backend: Generate refresh token (7 days, store hash in DB)
    Backend->>Frontend: Redirect to /#access_token=...&refresh_token=...
    Frontend->>Frontend: Extract tokens from fragment, store in localStorage
    Frontend->>Backend: API calls with Authorization: Bearer <access_token>
    Backend->>Backend: JwtAuthenticationFilter validates JWT
    Backend->>DB: Check jwt_blacklist
    Backend->>Frontend: Protected resource response

    Note over Frontend,Backend: Token Refresh (when access token expires)
    Frontend->>Backend: POST /api/auth/refresh {refresh_token}
    Backend->>DB: Validate refresh token hash, check revoked/expired
    Backend->>DB: Mark old token revoked, create new refresh token (rotation)
    Backend->>Backend: Generate new access JWT
    Backend->>Frontend: Return new access_token + refresh_token
"""

# ── Helper functions ───────────────────────────────────────────
def mermaid_to_png(mmd: str) -> io.BytesIO:
    """Render mermaid via mermaid.ink API (HTTPS, no browser needed)."""
    encoded = base64.urlsafe_b64encode(mmd.encode()).decode().rstrip("=")
    url = f"https://mermaid.ink/img/{encoded}"
    resp = requests.get(url, timeout=30)
    resp.raise_for_status()
    return io.BytesIO(resp.content)

def add_heading(doc: Document, text: str, level: int = 1):
    h = doc.add_heading(text, level=level)
    for run in h.runs:
        run.font.color.rgb = RGBColor(0x1B, 0x3A, 0x5C)
    return h

def add_code_block(doc: Document, text: str):
    p = doc.add_paragraph()
    p.style = 'Normal'
    run = p.add_run(text)
    run.font.name = 'Consolas'
    run.font.size = Pt(9)
    run.font.color.rgb = RGBColor(0x33, 0x33, 0x33)
    # Shading
    shading = OxmlElement('w:shd')
    shading.set(qn('w:fill'), 'F5F5F5')
    shading.set(qn('w:val'), 'clear')
    p.paragraph_format.element.get_or_add_pPr().append(shading)
    # Borders
    for border_name in ('top', 'left', 'bottom', 'right'):
        border = OxmlElement(f'w:{border_name}')
        border.set(qn('w:val'), 'single')
        border.set(qn('w:sz'), '4')
        border.set(qn('w:space'), '1')
        border.set(qn('w:color'), 'CCCCCC')
        p.paragraph_format.element.get_or_add_pPr().append(border)
    return p

def set_cell_shading(cell, color):
    shading = OxmlElement('w:shd')
    shading.set(qn('w:fill'), color)
    shading.set(qn('w:val'), 'clear')
    cell._tc.get_or_add_tcPr().append(shading)

def add_table(doc: Document, headers: list, rows: list, col_widths=None):
    table = doc.add_table(rows=1 + len(rows), cols=len(headers))
    table.style = 'Light Grid Accent 1'
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    # Header row
    for i, h in enumerate(headers):
        cell = table.rows[0].cells[i]
        cell.text = h
        for p in cell.paragraphs:
            p.alignment = WD_ALIGN_PARAGRAPH.CENTER
            for run in p.runs:
                run.bold = True
                run.font.color.rgb = RGBColor(0xFF, 0xFF, 0xFF)
                run.font.size = Pt(10)
        set_cell_shading(cell, '1B3A5C')
    # Data rows
    for r_idx, row in enumerate(rows):
        for c_idx, val in enumerate(row):
            cell = table.rows[r_idx + 1].cells[c_idx]
            cell.text = str(val)
            for p in cell.paragraphs:
                for run in p.runs:
                    run.font.size = Pt(10)
    if col_widths:
        for i, w in enumerate(col_widths):
            for row in table.rows:
                row.cells[i].width = Cm(w)
    return table

# ── Main generation ────────────────────────────────────────────
def main():
    doc = Document()

    # Styles
    style = doc.styles['Normal']
    font = style.font
    font.name = 'Calibri'
    font.size = Pt(11)
    style.paragraph_format.space_after = Pt(6)

    # Title page
    for _ in range(6):
        doc.add_paragraph()
    title = doc.add_paragraph()
    title.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = title.add_run('Student Bill History')
    run.bold = True
    run.font.size = Pt(36)
    run.font.color.rgb = RGBColor(0x1B, 0x3A, 0x5C)

    subtitle = doc.add_paragraph()
    subtitle.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = subtitle.add_run('Enterprise Software Development Mini Project')
    run.font.size = Pt(18)
    run.font.color.rgb = RGBColor(0x4A, 0x4A, 0x4A)

    for _ in range(2):
        doc.add_paragraph()

    meta = doc.add_paragraph()
    meta.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = meta.add_run(f'Prepared by: {AUTHOR_NAME}\nCourse: Enterprise Software Development\nGitHub: {REPO_URL}\nBranch: {BRANCH}\nDate: December 2026')
    run.font.size = Pt(12)
    run.font.color.rgb = RGBColor(0x66, 0x66, 0x66)

    doc.add_page_break()

    # Table of Contents
    add_heading(doc, 'Table of Contents', 1)
    toc_items = [
        '1. Introduction & Problem Statement',
        '2. Features & Modules Implemented',
        '3. System Architecture',
        '4. Database Design',
        '5. OAuth 2.0 Login Flow',
        '6. API Design & Contracts',
        '7. Exception Handling',
        '8. Technologies Used',
        '9. Screenshots',
        '10. Future Enhancements',
        'A. Appendix: Running the Application',
        'B. Appendix: GitHub Repository',
    ]
    for item in toc_items:
        p = doc.add_paragraph(item)
        p.paragraph_format.space_after = Pt(2)

    doc.add_page_break()

    # 1. Introduction & Problem Statement
    add_heading(doc, '1. Introduction & Problem Statement', 1)
    add_heading(doc, '1.1 Project Overview', 2)
    doc.add_paragraph(
        'The Student Bill History application is a full-stack web application developed as part of the '
        'Enterprise Software Development (ESD) mini-project. It allows students to securely log in using '
        'their university Google accounts and view their fee bill history, including due bills, paid bills '
        'with installment breakdowns, and the ability to download official fee receipts as PDFs.'
    )
    add_heading(doc, '1.2 Problem Statement', 2)
    doc.add_paragraph('Educational institutions need a secure, role-based system for students to access their fee payment history. The key requirements were:')
    requirements = [
        ('Student View Bill History: ', 'Allow students to log in and view due bills and all previously paid bills'),
        ('Installment Tracking: ', 'When bills are paid in multiple installments, show each separate payment along with the total'),
        ('Fee Receipt Download: ', 'Provide an option to download official fee receipts as PDF documents'),
        ('Role-Based Access Control: ', 'Separate Admin and Normal User roles with different permissions'),
        ('Google OAuth 2.0 Integration: ', 'Secure authentication using university Google accounts'),
        ('Stateless Authentication: ', 'JWT-based authentication with shared blacklist for multi-server deployments'),
    ]
    for bold, normal in requirements:
        p = doc.add_paragraph(style='List Bullet')
        run = p.add_run(bold)
        run.bold = True
        run.font.size = Pt(11)
        run = p.add_run(normal)
        run.font.size = Pt(11)

    add_heading(doc, '1.3 Scope', 2)
    doc.add_paragraph('In Scope:')
    for item in ['Student bill viewing, installment display, PDF receipt generation',
                 'Google OAuth login, RBAC, JWT authentication with blacklist']:
        doc.add_paragraph(item, style='List Bullet')
    doc.add_paragraph('Out of Scope:')
    for item in ['Payment processing, bill creation/modification by students',
                 'Notification systems, mobile app']:
        doc.add_paragraph(item, style='List Bullet')

    doc.add_page_break()

    # 2. Features & Modules Implemented
    add_heading(doc, '2. Features & Modules Implemented', 1)
    add_heading(doc, '2.1 Core Features', 2)
    add_table(doc,
        ['Feature', 'Description', 'Status'],
        [
            ['Google OAuth 2.0 Login', 'Secure authentication using university Google accounts with RBAC email allow-list', '✅ Complete'],
            ['JWT Authentication', 'Stateless HS256-signed tokens with 60-minute validity', '✅ Complete'],
            ['Token Blacklist', 'Shared MySQL table for token revocation across server instances', '✅ Complete'],
            ['Refresh Tokens', 'Long-lived (7 days) with rotation and revocation', '✅ Complete'],
            ['Role-Based Access Control', 'ADMIN (all students) vs USER (own bills only)', '✅ Complete'],
            ['Bill Dashboard', 'Tabbed view: All Bills / Due Bills / Paid Bills', '✅ Complete'],
            ['Installment Display', 'Each payment shown with receipt number, date, amount, mode, transaction ID', '✅ Complete'],
            ['Payment Totals', 'Running total of paid amount displayed for multi-installment bills', '✅ Complete'],
            ['PDF Receipt Download', 'Professional fee receipts generated via iText library', '✅ Complete'],
            ['Admin Dashboard', 'Student picker to inspect any student\'s bills', '✅ Complete'],
            ['Session Management', 'Secure logout with token blacklisting, admin revoke all sessions', '✅ Complete'],
        ],
        col_widths=[4, 10, 2.5]
    )

    add_heading(doc, '2.2 Backend Modules', 2)
    add_table(doc,
        ['Module', 'Package', 'Responsibility'],
        [
            ['Security', 'com.student.billhistory.security', 'JWT provider, filter, OAuth handlers, RBAC service'],
            ['Controllers', 'com.student.billhistory.controller', 'REST endpoints for auth, bills, admin'],
            ['Services', 'com.student.billhistory.service', 'Business logic, data access, PDF generation'],
            ['Entities', 'com.student.billhistory.entity', 'JPA entities mapped to database tables'],
            ['Repositories', 'com.student.billhistory.repository', 'Spring Data JPA repositories'],
            ['DTOs', 'com.student.billhistory.dto', 'API request/response contracts'],
            ['Exceptions', 'com.student.billhistory.exception', 'Global exception handling'],
        ],
        col_widths=[3, 6, 8]
    )

    add_heading(doc, '2.3 Frontend Modules', 2)
    add_table(doc,
        ['Component', 'File', 'Responsibility'],
        [
            ['App', 'App.jsx', 'Main layout, auth state, JWT storage, routing'],
            ['Login', 'components/Login.jsx', 'Google OAuth initiation, token extraction from fragment'],
            ['BillHistory', 'components/BillHistory.jsx', 'Tabbed bill dashboard, installments, receipt download'],
        ],
        col_widths=[3, 5, 9]
    )

    doc.add_page_break()

    # 3. System Architecture
    add_heading(doc, '3. System Architecture', 1)
    doc.add_paragraph('The following diagram illustrates the high-level architecture with all major components and data flows.')
    try:
        png = mermaid_to_png(ARCHITECTURE_MMD)
        doc.add_picture(png, width=Inches(6.5))
        doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
    except Exception as e:
        doc.add_paragraph(f'[Architecture diagram could not be rendered: {e}]')
        add_code_block(doc, ARCHITECTURE_MMD)

    doc.add_paragraph()
    doc.add_paragraph('Key architectural decisions:')
    for item in [
        'Stateless JWT authentication enables horizontal scaling — no server-side sessions',
        'Shared MySQL blacklist (jwt_blacklist) allows multiple server instances to reject revoked tokens',
        'Refresh token rotation (one-time use) limits blast radius of token theft',
        'Google OAuth 2.0 for identity, custom JWT for stateless sessions — hybrid approach',
        'React SPA consumes REST API; tokens passed via Authorization header',
    ]:
        doc.add_paragraph(item, style='List Bullet')

    doc.add_page_break()

    # 4. Database Design
    add_heading(doc, '4. Database Design', 1)
    add_heading(doc, '4.1 Entity-Relationship Diagram', 2)
    doc.add_paragraph('The ER diagram shows all tables including the new authentication tables.')
    try:
        png = mermaid_to_png(ER_MMD)
        doc.add_picture(png, width=Inches(6.5))
        doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
    except Exception as e:
        doc.add_paragraph(f'[ER diagram could not be rendered: {e}]')
        add_code_block(doc, ER_MMD)

    add_heading(doc, '4.2 Table Descriptions', 2)
    tables = [
        ('students', 'Core entity from class diagram. Stores student profile, academic info, and login credentials (username/password added by alter script).'),
        ('bills', 'Fee bills assigned to students. Status: DUE, PARTIALLY_PAID, PAID derived from payments.'),
        ('student_payments', 'Individual payment installments linked to bills. Each has unique receipt_number.'),
        ('app_users', 'Google OAuth users with RBAC role (ADMIN/USER). Role assigned from email allow-lists on each login.'),
        ('jwt_blacklist', 'Revoked access token JTIs with expiration. Checked by JwtAuthenticationFilter on every request.'),
        ('refresh_tokens', 'Long-lived refresh tokens for JWT rotation. Stored as SHA-256 hash; supports revocation and rotation chain.'),
    ]
    for name, desc in tables:
        p = doc.add_paragraph()
        run = p.add_run(f'{name}: ')
        run.bold = True
        p.add_run(desc)

    add_heading(doc, '4.3 Migration Scripts', 2)
    doc.add_paragraph('All schema changes are versioned as SQL scripts in the database/ folder. Run init_database.sql to apply all:')
    add_code_block(doc,
        'mysql -u root -p < database/init_database.sql\n\n'
        '# Or run individually in order:\n'
        'mysql -u root -p < database/create_bill_history.sql\n'
        'mysql -u root -p < database/alter_bill_history.sql\n'
        'mysql -u root -p < database/insert_bill_history.sql\n'
        'mysql -u root -p < database/alter_oauth_rbac.sql\n'
        'mysql -u root -p < database/insert_oauth_rbac.sql\n'
        'mysql -u root -p < database/alter_jwt_blacklist.sql\n'
        'mysql -u root -p < database/alter_refresh_token.sql'
    )

    doc.add_page_break()

    # 5. OAuth 2.0 Login Flow
    add_heading(doc, '5. OAuth 2.0 Login Flow', 1)
    doc.add_paragraph('The sequence diagram shows the complete OAuth 2.0 + JWT flow including token refresh.')
    try:
        png = mermaid_to_png(AUTH_FLOW_MMD)
        doc.add_picture(png, width=Inches(6.5))
        doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
    except Exception as e:
        doc.add_paragraph(f'[Auth flow diagram could not be rendered: {e}]')
        add_code_block(doc, AUTH_FLOW_MMD)

    add_heading(doc, '5.1 Key Flow Steps', 2)
    steps = [
        ('User initiates login', 'Clicks "Login with Google" button in React app'),
        ('Frontend redirects to Google', 'OAuth 2.0 authorization request with openid, profile, email scopes'),
        ('Google consent', 'User grants permission; Google redirects to /login/oauth2/code/google'),
        ('Backend exchanges code', 'Spring Security OAuth2 client exchanges authorization code for tokens'),
        ('User profile extracted', 'Email, name, picture from ID token; role determined from allow-lists'),
        ('AppUser upserted', 'app_users table created/updated with last_login_at timestamp'),
        ('JWT pair generated', 'Access token (60 min) + Refresh token (7 days, hash stored in DB)'),
        ('Frontend receives tokens', 'Redirect to /#access_token=...&refresh_token=...; tokens stored in localStorage'),
        ('API calls authenticated', 'Authorization: Bearer <access_token> header on all requests'),
        ('Filter validates JWT', 'Signature, expiry, blacklist check; sets SecurityContext'),
        ('Token refresh', 'POST /api/auth/refresh with refresh token → new access + refresh pair (rotation)'),
        ('Logout', 'Access token blacklisted; refresh token revoked in DB'),
    ]
    for i, (title, desc) in enumerate(steps, 1):
        p = doc.add_paragraph()
        run = p.add_run(f'{i}. {title}: ')
        run.bold = True
        p.add_run(desc)

    doc.add_page_break()

    # 6. API Design & Contracts
    add_heading(doc, '6. API Design & Contracts', 1)
    add_heading(doc, '6.1 Authentication Endpoints', 2)
    add_table(doc,
        ['Method', 'Endpoint', 'Description', 'Auth'],
        [
            ['GET', '/oauth2/authorization/google', 'Initiate Google OAuth flow', 'Public'],
            ['GET', '/login/oauth2/code/google', 'OAuth callback (Spring Security)', 'Public'],
            ['POST', '/api/auth/login', 'Validate OAuth tokens, return user info', 'Public*'],
            ['POST', '/api/auth/refresh', 'Rotate refresh token, return new access+refresh', 'Public*'],
            ['GET', '/api/auth/me', 'Current user info from JWT', 'JWT'],
            ['POST', '/api/auth/logout', 'Blacklist access token + revoke refresh token', 'JWT'],
            ['POST', '/api/auth/admin/revoke/{email}', 'Admin: revoke all sessions for user', 'JWT (ADMIN)'],
        ],
        col_widths=[2, 4.5, 6.5, 2.5]
    )
    doc.add_paragraph('* Public but requires valid tokens in request body')

    add_heading(doc, '6.2 Bill Endpoints', 2)
    add_table(doc,
        ['Method', 'Endpoint', 'Description', 'Auth', 'RBAC'],
        [
            ['GET', '/api/bills/me', 'Current user\'s bills with payments', 'JWT', 'USER/ADMIN'],
            ['GET', '/api/bills/me/due', 'Due bills only', 'JWT', 'USER/ADMIN'],
            ['GET', '/api/bills/me/paid', 'Paid/partially paid bills', 'JWT', 'USER/ADMIN'],
            ['GET', '/api/bills/{billId}/receipt', 'Download PDF fee receipt', 'JWT', 'USER/ADMIN'],
            ['GET', '/api/admin/students', 'All students (for admin picker)', 'JWT', 'ADMIN'],
            ['GET', '/api/admin/bills', 'All bills with student names', 'JWT', 'ADMIN'],
        ],
        col_widths=[2, 4.5, 5.5, 2, 2]
    )

    add_heading(doc, '6.3 Sample Responses', 2)
    add_heading(doc, 'GET /api/bills/me', 3)
    add_code_block(doc,
        '[\n'
        '  {\n'
        '    "id": "BILL001",\n'
        '    "studentId": "STU001",\n'
        '    "description": "Semester 3 Tuition Fee",\n'
        '    "totalAmount": 50000.00,\n'
        '    "paidAmount": 0.00,\n'
        '    "dueAmount": 50000.00,\n'
        '    "dueDate": "2026-07-15",\n'
        '    "status": "DUE",\n'
        '    "payments": []\n'
        '  },\n'
        '  {\n'
        '    "id": "BILL002",\n'
        '    "studentId": "STU001",\n'
        '    "description": "Hostel Fee",\n'
        '    "totalAmount": 30000.00,\n'
        '    "paidAmount": 15000.00,\n'
        '    "dueAmount": 15000.00,\n'
        '    "dueDate": "2026-08-01",\n'
        '    "status": "PARTIALLY_PAID",\n'
        '    "payments": [\n'
        '      {"id": "PAY001", "billId": "BILL002", "amount": 10000.00,\n'
        '       "paymentDate": "2026-06-10T10:00:00", "paymentMode": "UPI",\n'
        '       "transactionId": "TXN123456", "receiptNumber": "RCPT001"},\n'
        '      {"id": "PAY002", "billId": "BILL002", "amount": 5000.00,\n'
        '       "paymentDate": "2026-06-25T14:30:00", "paymentMode": "Net Banking",\n'
        '       "transactionId": "TXN789012", "receiptNumber": "RCPT002"}\n'
        '    ]\n'
        '  }\n'
        ']'
    )

    doc.add_page_break()

    # 7. Exception Handling
    add_heading(doc, '7. Exception Handling', 1)
    doc.add_paragraph('Global exception handling via @RestControllerAdvice (GlobalExceptionHandler):')
    exceptions = [
        ('ResourceNotFoundException', '404', 'Bill/student not found or access denied'),
        ('AccessDeniedException', '403', 'USER accessing admin endpoint, or accessing another student\'s bill'),
        ('AuthenticationException', '401', 'Invalid/expired JWT, missing token, blacklisted token'),
        ('ValidationException', '400', 'Invalid request body (e.g., missing refresh token)'),
        ('Exception (catch-all)', '500', 'Unexpected server errors with generic message'),
    ]
    add_table(doc,
        ['Exception', 'HTTP Status', 'Scenario'],
        exceptions,
        col_widths=[4, 2, 11]
    )

    doc.add_page_break()

    # 8. Technologies Used
    add_heading(doc, '8. Technologies Used', 1)
    add_heading(doc, '8.1 Backend', 2)
    add_table(doc,
        ['Technology', 'Version', 'Purpose'],
        [
            ['Java', '21 (LTS)', 'Programming language'],
            ['Spring Boot', '3.2.5', 'Application framework'],
            ['Spring Security', '6.2', 'Authentication, authorization, OAuth2'],
            ['Spring Data JPA', '3.2', 'Database abstraction'],
            ['MySQL Connector/J', '8.0+', 'Database driver'],
            ['Hibernate', '6.4', 'ORM provider'],
            ['JJWT', '0.12.5', 'JWT generation/validation (HS256)'],
            ['iText', '5.5.13.3', 'PDF generation'],
            ['Lombok', 'Latest', 'Boilerplate reduction'],
            ['Maven', '3.9.6', 'Build tool'],
        ],
        col_widths=[4.5, 2, 10.5]
    )

    add_heading(doc, '8.2 Frontend', 2)
    add_table(doc,
        ['Technology', 'Version', 'Purpose'],
        [
            ['React', '18.2', 'UI library'],
            ['Vite', '5.x', 'Build tool & dev server'],
            ['Axios', '1.6', 'HTTP client with interceptors'],
            ['CSS Variables', 'Native', 'Design system (colors, spacing, typography)'],
        ],
        col_widths=[4.5, 2, 10.5]
    )

    add_heading(doc, '8.3 Infrastructure & Tools', 2)
    add_table(doc,
        ['Tool', 'Version', 'Purpose'],
        [
            ['MySQL', '8.0+', 'Relational database'],
            ['Google Cloud Console', '-', 'OAuth 2.0 provider'],
            ['Git/GitHub', '-', 'Version control'],
            ['Postman/curl', '-', 'API testing'],
        ],
        col_widths=[4, 2, 10]
    )

    add_heading(doc, '8.4 Design System (Frontend)', 2)
    for item in [
        'Typography: Inter (UI) + JetBrains Mono (code/receipts)',
        'Color Palette: Semantic tokens (primary, success, warning, danger) with light variants',
        'Spacing: 4px base unit scale',
        'Border Radius: sm (6px), md (10px), lg (16px), full (9999px)',
        'Shadows: 4 elevation levels',
        'Transitions: 150ms/250ms standard durations',
        'Responsive: Mobile-first (1024px, 768px breakpoints)',
        'Accessibility: Focus-visible, ARIA labels, semantic HTML, reduced motion',
    ]:
        doc.add_paragraph(item, style='List Bullet')

    doc.add_page_break()

    # 9. Screenshots
    add_heading(doc, '9. Screenshots', 1)
    doc.add_paragraph('Note: Placeholders for screenshots to be added later.')
    screenshots = [
        ('9.1 Login Page', 'Login page showing "Student Bill History" header, Google Sign-in button, demo credentials'),
        ('9.2 Bill Dashboard - All Bills Tab (Normal User)', 'Tabbed interface with All/Due/Paid tabs, bill cards showing description, status badge, amounts, installment table with receipt numbers, Download Receipt button'),
        ('9.3 Bill Dashboard - Due Bills Tab', 'Filtered view showing only DUE status bills with red status badges and due amounts highlighted'),
        ('9.4 Bill Dashboard - Paid Bills Tab', 'Filtered view showing PAID and PARTIALLY_PAID bills with green/orange status badges, installment tables expanded'),
        ('9.5 Installment Detail View', 'Expanded bill card showing payment table with columns: Receipt No., Date, Amount, Mode, Transaction ID, Total Paid row'),
        ('9.6 PDF Fee Receipt', 'Generated PDF receipt with institution header, student details, bill details, payment breakdown, total, official seal placeholder'),
        ('9.7 Admin View - Student Picker', 'Admin dashboard with student dropdown showing all students, bill list updating based on selection'),
        ('9.8 Admin View - All Bills Overview', 'Admin viewing all students\' bills in a consolidated table with student name column'),
        ('9.9 API Responses (Postman)', 'POST /api/auth/login request/response; GET /api/bills/me response with installments; GET /api/bills/BILL002/receipt - PDF download; 401 error response for expired token; 403 error response for unauthorized admin access'),
    ]
    for title, desc in screenshots:
        p = doc.add_paragraph()
        run = p.add_run(title)
        run.bold = True
        run.font.size = Pt(12)
        doc.add_paragraph(desc)
        p = doc.add_paragraph()
        run = p.add_run('[SCREENSHOT PLACEHOLDER]')
        run.italic = True
        run.font.color.rgb = RGBColor(0x99, 0x99, 0x99)

    doc.add_page_break()

    # 10. Future Enhancements
    add_heading(doc, '10. Future Enhancements', 1)
    add_table(doc,
        ['Enhancement', 'Priority', 'Description'],
        [
            ['Refresh Tokens', 'High', 'Implement refresh token rotation for better security'],
            ['Rate Limiting', 'Medium', 'Add API rate limiting per user/IP'],
            ['Audit Logging', 'Medium', 'Track all bill views, downloads, admin actions'],
            ['Email Notifications', 'Low', 'Notify students of new bills, payment confirmations'],
            ['Payment Gateway Integration', 'Low', 'Actual payment processing (currently mock data only)'],
            ['Multi-language Support', 'Low', 'i18n for UI text'],
            ['Automated Blacklist Cleanup', 'Medium', 'Scheduled job to purge expired blacklist entries'],
            ['Docker/Kubernetes Deployment', 'High', 'Containerize for production deployment'],
            ['Integration Tests', 'Medium', 'Testcontainers for full-stack integration tests'],
            ['OpenAPI/Swagger Documentation', 'Medium', 'Auto-generated API documentation'],
        ],
        col_widths=[5, 2, 10]
    )

    doc.add_page_break()

    # Appendix A: Running the Application
    add_heading(doc, 'Appendix A: Running the Application', 1)
    add_heading(doc, 'Prerequisites', 2)
    for item in ['Java 21+', 'Maven 3.9+', 'Node.js 18+ / npm', 'MySQL 8.0+']:
        doc.add_paragraph(item, style='List Bullet')

    add_heading(doc, 'Database Setup', 2)
    add_code_block(doc,
        'mysql -u root -p < database/init_database.sql\n\n'
        '# Or run individually:\n'
        'mysql -u root -p < database/create_bill_history.sql\n'
        'mysql -u root -p < database/alter_bill_history.sql\n'
        'mysql -u root -p < database/insert_bill_history.sql\n'
        'mysql -u root -p < database/alter_oauth_rbac.sql\n'
        'mysql -u root -p < database/insert_oauth_rbac.sql\n'
        'mysql -u root -p < database/alter_jwt_blacklist.sql\n'
        'mysql -u root -p < database/alter_refresh_token.sql'
    )

    add_heading(doc, 'Configuration', 2)
    doc.add_paragraph('Create backend/src/main/resources/application.properties from .example:')
    add_code_block(doc,
        'spring.datasource.password=your_mysql_password\n'
        'spring.security.oauth2.client.registration.google.client-id=your_client_id\n'
        'spring.security.oauth2.client.registration.google.client-secret=your_client_secret\n'
        'app.jwt.secret=your_base64_encoded_256bit_secret\n'
        'app.security.admin-emails=shaileshuniv@gmail.com\n'
        'app.security.user-emails=shaileshunivpg@gmail.com\n'
        'app.oauth.frontend-url=http://localhost:5173'
    )

    add_heading(doc, 'Run Backend', 2)
    add_code_block(doc,
        'cd backend\n'
        'mvn spring-boot:run\n'
        '# Runs on http://localhost:8080'
    )

    add_heading(doc, 'Run Frontend', 2)
    add_code_block(doc,
        'cd frontend\n'
        'npm install\n'
        'npm run dev\n'
        '# Runs on http://localhost:5173'
    )

    add_heading(doc, 'Demo Accounts', 2)
    add_table(doc,
        ['Role', 'Email', 'Access'],
        [
            ['Admin', 'shaileshuniv@gmail.com', 'All students\' bills, admin endpoints'],
            ['User', 'shaileshunivpg@gmail.com', 'Only STU001 bills'],
        ],
        col_widths=[2.5, 6, 8.5]
    )

    doc.add_page_break()

    # Appendix B: GitHub Repository
    add_heading(doc, 'Appendix B: GitHub Repository', 1)
    doc.add_paragraph(f'Main Repository: {REPO_URL}')
    doc.add_paragraph(f'JWT Implementation Branch: {BRANCH}')
    add_heading(doc, 'Key Commits', 2)
    commits = [
        ('e26e559', 'Add refresh token mechanism: RefreshToken entity, JWT rotation, database migration'),
        ('b41beed', 'docs: update Word report with mermaid diagrams'),
        ('1940467', 'docs: add Word format project report (.docx)'),
        ('8785d79', 'feat(auth): implement JWT-based authentication with blacklist revocation'),
        ('94ef752', 'docs(db): add single-file PDF for the Database Design deliverable'),
    ]
    for hash_, msg in commits:
        p = doc.add_paragraph()
        run = p.add_run(hash_)
        run.bold = True
        run.font.size = Pt(11)
        run = p.add_run(f' — {msg}')
        run.font.size = Pt(11)

    # Save
    doc.save(OUTPUT_PATH)
    print(f'Report saved to {OUTPUT_PATH}')

if __name__ == '__main__':
    main()