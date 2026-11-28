# DukaanVoice (दुकानवॉयस)

> **"Your business. Your language. Just speak."**

DukaanVoice is a modern, multilingual, voice-first business management platform designed specifically for Indian street vendors, kirana shopkeepers, and small traders.

This repository contains the complete full-stack foundation:
- **Backend**: Spring Boot 3.3.5 (Java 21), Spring Security, Spring Data JPA, JWT Authentication, BCrypt password hashing.
- **Frontend**: Vanilla HTML5, CSS3, ES6+ JavaScript modules using the browser native **Fetch API**, mobile-first shopkeeper design system, and English/Hindi language toggle.
- **Static Asset Serving**: Embedded directly in Spring Boot (`src/main/resources/static/`), allowing the entire application to be served from a single unified server at `http://localhost:8080/`.
- **Database**: MySQL 8+ schema with relational constraints, indexes, and realistic Kirana store dataset.
- **Backup**: Original React frontend preserved in `frontend-react-backup/`.

---

## 1. Project Monorepo Structure

```
DukaanVoice/
├── backend/                       # Spring Boot 3.3.5 (Java 21) REST API & Web Server
│   ├── src/main/java/com/dukaanvoice/
│   │   ├── config/               # SecurityConfig (Permits static assets, secures /api/**)
│   │   ├── controller/           # REST API Controllers (Auth, Customer, Ledger, Expense, Dashboard, Report, Health)
│   │   ├── dto/                  # Request & Response DTOs
│   │   ├── entity/               # JPA Entities (User, Customer, Category, LedgerEntry, Expense)
│   │   ├── exception/            # GlobalExceptionHandler & custom exceptions
│   │   ├── repository/          # Spring Data JPA repositories & SQL projections
│   │   ├── security/             # JWT utilities, user details, security context helpers
│   │   └── service/              # Business logic with multi-tenant isolation
│   ├── src/main/resources/
│   │   ├── static/               # Embedded Vanilla Frontend (HTML, CSS, JS)
│   │   │   ├── css/style.css
│   │   │   ├── js/ (api.js, auth.js, formatters.js, i18n.js, nav.js, modals.js, page scripts)
│   │   │   └── *.html (index, login, register, customers, customer-details, add-customer, add-transaction, expenses, reports)
│   │   ├── application.properties
│   │   └── application-local.properties
│   ├── src/test/resources/       # application-test.properties (H2 in MySQL mode)
│   ├── mvnw.cmd & mvnw           # Self-contained Maven wrapper scripts
│   └── pom.xml
├── frontend/                      # Standalone Vanilla HTML5/CSS3/JS Source
│   ├── css/style.css             # Shopkeeper mobile-first responsive design system
│   ├── js/
│   │   ├── api.js                # Native Fetch API client with Bearer token injection
│   │   ├── auth.js               # JWT session management & page authentication guards
│   │   ├── formatters.js         # INR Currency (₹) and Indian date formatting
│   │   ├── i18n.js               # English / Hindi translations & auto-binding
│   │   ├── nav.js                # Reusable navigation header and mobile bottom bar
│   │   ├── modals.js             # Reusable Udhaar/Jama & Expense recording modals
│   │   └── (dashboard.js, customers.js, customer-details.js, expenses.js, reports.js, etc.)
│   ├── index.html                # Main Dashboard
│   ├── login.html & register.html
│   ├── customers.html & add-customer.html & customer-details.html
│   ├── add-transaction.html
│   ├── expenses.html
│   └── reports.html
├── frontend-react-backup/         # Original React + Vite frontend backup
├── database/
│   ├── schema.sql                # Complete MySQL 8.0+ schema with constraints & indexes
│   └── sample-data.sql           # Realistic Kirana store sample records
├── docs/
│   ├── API.md                    # Complete REST API specification
│   ├── ARCHITECTURE.md           # Architecture, security & financial integrity blueprint
│   ├── MIGRATION_PLAN.md         # Frontend React to Vanilla migration documentation
│   └── PLAN.md                   # Project foundation plan
├── .env.example
├── .gitignore
└── README.md
```

---

## 2. Implemented Features

### Backend Functionality
- [x] **User Registration & Login**: Email verification, BCrypt password hashing, and signed JWT token issuance.
- [x] **Strict Multi-Tenant Isolation**: Authenticated shopkeepers can only access their own customers, ledger entries, and expenses. The user identity is extracted strictly from the JWT security context via `SecurityUtils`.
- [x] **Customer CRUD**: Create, read, search by name/phone, update, and delete customer accounts.
- [x] **Dynamic Balance Calculation**: Outstanding balances are derived from immutable credit/payment entries:
  $$\text{Outstanding Balance} = \sum(\text{CREDIT\_GIVEN}) - \sum(\text{PAYMENT\_RECEIVED})$$
- [x] **Idempotency Strategy**: Duplicate transactions on network retries are identified and rejected via `idempotencyKey`.
- [x] **Expense Management**: Record daily shop expenses with categories and payment modes (`CASH`, `UPI`, `BANK_TRANSFER`).
- [x] **Daily Business Summary & Dashboard Statistics**: Aggregates total receivable market udhaar, today's credit given, cash collected, daily expenses, and net cashflow.
- [x] **Global Error Handling**: Standardized `ApiErrorResponse` with structured field validation errors.

### Phase 2: AI-Powered Multilingual Voice Assistant
- [x] **Natural Voice Commands**: Understands Hindi, Indian English, and Hinglish phrases (e.g., *"रमेश को 250 का उधार दिया"*, *"Received 500 from Priya"*, *"दुकान के लिए 120 का दूध लिया"*, *"अमित का हिसाब दिखाओ"*).
- [x] **Official Gemini Developer API**: Configurable default model `gemini-3.8-flash` via `GEMINI_MODEL`, invoked strictly from the Spring Boot backend using Spring 6 `RestClient`.
- [x] **Backend Entity & Customer Resolution**: Gemini extracts the spoken customer name; the Java backend independently matches the customer against the authenticated shopkeeper's database records. Never trusts the LLM to invent customer IDs.
- [x] **Ambiguity Handling**: If multiple registered customers match the spoken name (e.g., "Ramesh Kumar" and "Ramesh Yadav"), returns `AMBIGUOUS_CUSTOMER` and presents a disambiguation picker to the shopkeeper.
- [x] **Financial Transaction Safeguards**:
  - Never saves transactions directly from voice recognition.
  - Mandatory confirmation card before creating any ledger entry or expense.
  - Positive amount validation and backend idempotency key generation.
  - Read-only `VIEW_CUSTOMER` commands open the customer's ledger without creating financial entries.
- [x] **Speech Recognition & Text Fallback**: Web Speech API (`hi-IN` / `en-IN`) with live pulse animation, plus a seamless text-input fallback for unsupported browsers or mic denial.

### Frontend Functionality (Vanilla HTML5 / CSS3 / ES6+)
- [x] **Native Fetch API Integration (`js/api.js`)**: All HTTP requests use browser-native `fetch()` with automatic Bearer token injection and 401 session expiration redirects.
- [x] **Authentication & Protected Pages (`js/auth.js`)**: `requireAuth()` guards internal pages and redirects unauthenticated users to `login.html`.
- [x] **Mobile-First Responsive Design (`css/style.css`)**: Large tap targets for touchscreens, high-contrast directional colors (Crimson for Udhaar, Emerald Green for Jama), and sticky mobile bottom navigation.
- [x] **INR Currency Formatting (`js/formatters.js`)**: Precise formatting with the ₹ symbol (e.g., `₹1,250.00`).
- [x] **English / Hindi Language Toggle (`js/i18n.js`)**: Instant terminology switching across all pages (*Udhaar*, *Jama*, *Hisaab Barabar*, *Dukaan Kharcha*, *Aaj Ka Karobar*).
- [x] **Reusable UI Components (`js/nav.js` & `js/modals.js`)**: Unified header and bottom navigation, quick transaction modal with amount chips (+100, +200, +500, +1000, +2000), and expense modal.
- [x] **Pages**: Login, Register, Dashboard, Customers, Add Customer, Customer Details & Ledger Timeline, Add Transaction, Expenses, Daily Reports.

---

## 3. Database Setup (MySQL 8.0+)

1. Start your local MySQL service.
2. Log into MySQL and run the schema and sample data scripts:
   ```powershell
   mysql -u root -p < database\schema.sql
   mysql -u root -p < database\sample-data.sql
   ```
3. Pre-configured demo users for testing:
   - **Shopkeeper 1**: `ramesh.kirana@example.com` / `Password@123` (Ramesh Kirana Store)
   - **Shopkeeper 2**: `suresh.store@example.com` / `Password@123` (Verma Daily Needs)

---

## 4. Running the Application on Windows

### Unified Execution (Recommended)
Because the frontend is embedded directly into Spring Boot static resources, you can run the entire platform with a single command:
```powershell
# Navigate to the backend directory
cd backend

# Launch Spring Boot using the included Maven wrapper
.\mvnw.cmd spring-boot:run
```
- Open `http://localhost:8080/` in your browser.
- Login page: `http://localhost:8080/login.html` (includes one-click **"Use Demo Kirana Store"** button).
- Health check: `http://localhost:8080/api/health`.

### Standalone Frontend Execution (Alternative)
If you prefer running the `frontend/` directory with a local static web server:
```powershell
cd frontend
# Using Python
python -m http.server 3000

# OR using npx serve
npx serve -l 3000
```
Open `http://localhost:3000/`.

---

## 5. Test Suite Verification

### Running Backend Tests
```powershell
cd backend
.\mvnw.cmd test
```

**Results**:
```
[INFO] Running com.dukaanvoice.controller.VoiceControllerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.dukaanvoice.integration.TenantIsolationIntegrationTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.dukaanvoice.service.AuthServiceTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.dukaanvoice.service.CustomerServiceTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.dukaanvoice.service.LedgerServiceTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.dukaanvoice.service.VoiceServiceTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] Results: Tests run: 23, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

---

## 6. Gemini API Setup

To enable the multilingual voice assistant:
1. Obtain an API key from Google AI Studio: [https://aistudio.google.com/](https://aistudio.google.com/)
2. Set the environment variable in your terminal before running:
   ```powershell
   $env:GEMINI_API_KEY="your_api_key_here"
   $env:GEMINI_MODEL="gemini-3.8-flash"  # Optional, defaults to gemini-3.8-flash
   ```
3. Alternatively, pass it in `application-local.properties` or launch with:
   ```powershell
   .\mvnw.cmd spring-boot:run -Dspring-boot.run.arguments="--gemini.api.key=your_key"
   ```
*Note: If the key is not set, the platform runs normally and the voice modal displays clear setup instructions without crashing.*
