# Student Bill History - Spring Boot + ReactJS

A minimal implementation of the "Student View Bill History" feature with:
- Spring Boot backend (Java 21, Maven)
- ReactJS frontend (Vite, React 18)
- MySQL persistence (Spring Data JPA) - schema per the Academic-ERP class diagram
- Student login (username/password stored in `students`)
- View due bills and paid bills
- Installment payments display with totals
- PDF receipt download

## Project Structure

```
bill-history-project/
├── backend/                 # Spring Boot application
│   ├── src/main/java/com/student/billhistory/
│   │   ├── BillHistoryApplication.java
│   │   ├── controller/
│   │   │   ├── AuthController.java
│   │   │   └── BillController.java
│   │   ├── dto/                # API views (JSON contract for the frontend)
│   │   │   ├── AuthRequest.java
│   │   │   ├── AuthResponse.java
│   │   │   ├── BillDTO.java
│   │   │   ├── PaymentDTO.java
│   │   │   └── StudentDTO.java
│   │   ├── entity/             # JPA entities mapped to the class diagram
│   │   │   ├── Bill.java
│   │   │   ├── Student.java
│   │   │   ├── StudentBill.java
│   │   │   └── StudentPayment.java
│   │   ├── repository/         # Spring Data JPA repositories
│   │   │   ├── BillRepository.java
│   │   │   ├── StudentBillRepository.java
│   │   │   ├── StudentPaymentRepository.java
│   │   │   └── StudentRepository.java
│   │   └── service/
│   │       ├── DataService.java
│   │       └── ReceiptService.java
│   └── pom.xml
├── database/                # DB design doc + SQL scripts (run in this order)
│   ├── DATABASE_DESIGN.md
│   ├── create_bill_history.sql
│   ├── alter_bill_history.sql
│   └── insert_bill_history.sql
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
mysql -u root -p < database/create_bill_history.sql   # tables per class diagram
mysql -u root -p < database/alter_bill_history.sql    # app-driven additions (login, receipts)
mysql -u root -p < database/insert_bill_history.sql   # seed demo data
```

Connection settings live in `backend/src/main/resources/application.properties`
(database `studentDB`). Hibernate runs with `ddl-auto=validate`. See
[database/DATABASE_DESIGN.md](database/DATABASE_DESIGN.md) for the full
class-diagram-to-table mapping.

## Features

1. **Student Login**: Static authentication with username/password
2. **View All Bills**: Tabbed view for All, Due, and Paid bills
3. **Bill Details**: Shows description, due date, total/paid/due amounts
4. **Installment Payments**: Displays each payment with receipt number, date, amount, mode, transaction ID
5. **Payment Totals**: Shows total paid amount for bills with multiple installments
6. **PDF Receipt Download**: Generates professional fee receipt PDF using iText

## Demo Credentials

- **Username**: `student1`
- **Password**: `password123`

## Sample Data

The system includes 4 sample bills:
1. **BILL001** - Semester 3 Tuition Fee (₹50,000) - **DUE**
2. **BILL002** - Hostel Fee (₹30,000) - **PARTIALLY_PAID** (2 installments: ₹10,000 + ₹8,000)
3. **BILL003** - Semester 2 Exam Fee (₹5,000) - **PAID** (2 installments: ₹3,000 + ₹2,000)
4. **BILL004** - Library Fine (₹500) - **PAID** (1 payment)

## Running the Application

### Backend (Spring Boot)

```bash
cd backend
# Using Maven wrapper (if available) or installed Maven
mvn spring-boot:run
```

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
| POST | `/api/auth/login` | Student login |
| GET | `/api/bills/student/{studentId}` | Get all bills for student |
| GET | `/api/bills/student/{studentId}/due` | Get due bills |
| GET | `/api/bills/student/{studentId}/paid` | Get paid/partially paid bills |
| GET | `/api/bills/{billId}` | Get bill by ID |
| GET | `/api/bills/{billId}/payments` | Get payments for a bill |
| GET | `/api/bills/{billId}/receipt` | Download PDF receipt |

## Tech Stack

- **Backend**: Spring Boot 3.2.5, Java 21, Maven, iText 5.5.13 (PDF generation), Lombok
- **Frontend**: React 18, Vite 5, Axios (HTTP client)

## License

MIT