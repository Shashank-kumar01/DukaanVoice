# DukaanVoice (दुकानवॉयस)

> **"Your business. Your language. Just speak."**

DukaanVoice is a modern, multilingual, voice-first business management platform designed specifically for Indian street vendors, kirana shopkeepers, and small traders.

This repository contains the complete full-stack foundation:
- **Backend**: Spring Boot 3.3.5 (Java 21), Spring Security, Spring Data JPA, JWT Authentication, BCrypt password hashing.
- **Frontend**: Vanilla HTML5, CSS3, ES6+ JavaScript modules using the browser native **Fetch API**, mobile-first shopkeeper design system, and English/Hindi language toggle.
- **Static Asset Serving**: Embedded directly in Spring Boot (`src/main/resources/static/`), allowing the entire application to be served from a single unified server at `http://localhost:8080/`.
- **Database**: MySQL 8+ schema with relational constraints, indexes, Flyway database migrations, and realistic Kirana store dataset.
- **Containerization**: Root `docker-compose.yml` and multi-stage `Dockerfile` for zero-configuration, single-command execution.
- **Backup**: Original React frontend preserved in `frontend-react-backup/`.

---

## 1. Project Monorepo Structure

```text
DukaanVoice/
├── backend/                        # Spring Boot 3.3.5 (Java 21) REST API & Web Server
│   ├── src/main/java/com/dukaanvoice/
│   │   ├── DukaanVoiceApplication.java # Spring Boot entry point (root package)
│   │   ├── config/                 # SecurityConfig & RateLimitingFilter
│   │   ├── controller/             # REST API Controllers (Auth, Customer, Ledger, Expense, Voice, Health)
│   │   ├── dto/                    # Request & Response DTOs
│   │   ├── entity/                 # JPA Entities (User, Customer, Category, LedgerEntry, Expense)
│   │   ├── exception/              # GlobalExceptionHandler & custom exceptions
│   │   ├── repository/             # Spring Data JPA repositories & SQL projections
│   │   ├── security/               # JWT utilities, user details, SecurityUtils
│   │   └── service/                # Business logic with multi-tenant isolation
│   ├── src/main/resources/
│   │   ├── db/migration/           # Flyway versioned migrations (V1 to V4)
│   │   ├── static/                 # Embedded Vanilla Frontend (HTML5, CSS3, ES6+ JS)
│   │   │   ├── css/style.css       # Mobile-first shopkeeper design system
│   │   │   ├── js/                 # Modular client scripts (api, auth, formatters, i18n, nav, modals)
│   │   │   └── *.html              # Shopkeeper views (index, login, register, customers, etc.)
│   │   ├── application.properties  # Default & development configuration
│   │   ├── application-prod.properties # Production configuration (strict security)
│   │   └── application-local.properties
│   ├── src/test/resources/         # application-test.properties (H2 in MySQL mode)
│   ├── mvnw.cmd & mvnw             # Self-contained Maven wrapper scripts
│   └── pom.xml                     # Maven project descriptor
├── frontend/                       # Standalone Vanilla HTML5/CSS3/JS source copy
├── frontend-react-backup/          # Original React + Vite frontend backup
├── database/
│   ├── schema.sql                  # MySQL 8.0+ schema with constraints & indexes
│   └── sample-data.sql             # Realistic Kirana store sample records
├── docs/
│   ├── API.md                      # Complete REST API specification
│   ├── ARCHITECTURE.md             # Architecture, security & financial integrity blueprint
│   ├── DEPLOYMENT_AWS_EC2.md       # Linux / AWS EC2 deployment guide
│   └── MIGRATION_PLAN.md           # React to Vanilla JS migration documentation
├── .dockerignore                   # Docker build context exclusion rules
├── .env.example                    # Environment variable template with safe placeholders
├── .gitignore                      # Git exclusions for IDE, build artifacts, and secrets
├── docker-compose.yml              # Single-command orchestration (MySQL 8 + Application)
├── Dockerfile                      # Multi-stage Java 21 LTS + Spring Boot Docker build
└── README.md                       # Project documentation & evaluator quick start
```

---

## 2. Implemented Features

### Backend Functionality
- [x] **User Registration & Login**: Email verification, BCrypt password hashing, and signed JWT token issuance.
- [x] **Strict Multi-Tenant Isolation**: Authenticated shopkeepers can only access their own customers, ledger entries, and expenses. The user identity is extracted strictly from the JWT security context via `SecurityUtils`.
- [x] **Customer CRUD**: Create, read, search by name/phone, update, and delete customer accounts.
- [x] **Dynamic Balance Calculation**: Outstanding balances are derived from immutable credit/payment entries:
  $$\text{Outstanding Balance} = \sum(\text{CREDIT\_GIVEN}) - \sum(\text{PAYMENT\_RECEIVED})$$
- [x] **Idempotency Strategy**: Duplicate transactions on network retries are identified and rejected via `idempotencyKey` and database unique constraints (`user_id`, `idempotency_key`).
- [x] **Expense Management**: Record daily shop expenses with categories and payment modes (`CASH`, `UPI`, `BANK_TRANSFER`).
- [x] **Daily Business Summary & Dashboard Statistics**: Aggregates total receivable market udhaar, today's credit given, cash collected, daily expenses, and net cashflow.
- [x] **Global Error Handling**: Standardized `ApiErrorResponse` with structured field validation errors.

### Phase 2: AI-Powered Multilingual Voice Assistant
- [x] **Natural Voice Commands**: Understands Hindi, Indian English, and Hinglish phrases (e.g., *"रमेश को 250 का उधार दिया"*, *"Received 500 from Priya"*, *"दुकान के लिए 120 का दूध लिया"*, *"अमित का हिसाब दिखाओ"*).
- [x] **Official Gemini Developer API**: Configurable default model `gemini-3.5-flash-lite` via `GEMINI_MODEL`, invoked strictly from the Spring Boot backend using Spring 6 `RestClient`.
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

## 3. Quick Start with Docker (Recommended for Evaluators)

Evaluators can launch the complete DukaanVoice full-stack system with a single command:

```bash
docker compose up --build
```

### Access URLs
- **Application**: [http://localhost:8080/](http://localhost:8080/)
- **Login Page**: [http://localhost:8080/login.html](http://localhost:8080/login.html)
- **Health Check**: [http://localhost:8080/api/health](http://localhost:8080/api/health)

### Evaluator Notes & Configuration Details
- **Zero-Config Startup**: No `.env` file is required for the default Docker demo. All parameters have safe container fallbacks.
- **Pre-Configured Demo Kirana Store**: The login page features a one-click **"✨ Use Demo Kirana Store (Ramesh Kumar)"** button that pre-fills credentials (`ramesh.kirana@example.com` / `Password@123`) for immediate testing.
- **Gemini API Key is Optional**: The core application, dashboard, customers, khata ledger, cashbook, expenses, and daily reports function fully without an API key. AI-dependent features (natural speech interpretation) display an informational configuration message if `GEMINI_API_KEY` is not provided.
- **Automated MySQL & Flyway Migrations**: MySQL starts automatically in an isolated container. Flyway automatically applies versioned database migrations (`V1` through `V4`) on first boot, provisioning all tables, constraints, admin seeds, and idempotency indexes.
- **Persistent Volume**: MySQL data persists in the named Docker volume `dukaanvoice_mysql_data`.
- **Internal Network Security**: MySQL is accessible internally to the application container on the Docker network (`dukaanvoice-net`) and is **not exposed on host port 3306**, avoiding port conflicts with local MySQL instances.
- **Stopping Containers**:
  - To stop the containers, use:
    ```bash
    docker compose down
    ```
  - To stop containers without deleting database data, do not use `docker compose down -v` (omitting `-v` preserves the persistent database volume).

---

## 4. Manual / Local Development Setup (Without Docker)

### 4.1 Database Setup (MySQL 8.0+)
1. Start your local MySQL service.
2. Log into MySQL and run the schema and sample data scripts:
   ```powershell
   mysql -u root -p < database\schema.sql
   mysql -u root -p < database\sample-data.sql
   ```
3. Pre-configured demo users for testing:
   - **Shopkeeper 1**: `ramesh.kirana@example.com` / `Password@123` (Ramesh Kirana Store)
   - **Shopkeeper 2**: `suresh.store@example.com` / `Password@123` (Verma Daily Needs)

### 4.2 Running Spring Boot Backend on Windows
Because the frontend is embedded directly into Spring Boot static resources, you can run the entire platform with a single command:
```powershell
# Navigate to the backend directory
cd backend

# Launch Spring Boot using the included Maven wrapper
.\mvnw.cmd spring-boot:run
```
- Open [http://localhost:8080/](http://localhost:8080/) in your browser.
- Login page: [http://localhost:8080/login.html](http://localhost:8080/login.html).
- Health check: [http://localhost:8080/api/health](http://localhost:8080/api/health).

### 4.3 Standalone Frontend Execution (Alternative)
If you prefer running the `frontend/` directory with a local static web server:
```powershell
cd frontend
# Using Python
python -m http.server 3000

# OR using npx serve
npx serve -l 3000
```
Open [http://localhost:3000/](http://localhost:3000/).

---

## 5. Test Suite Verification

### Running Backend Tests
```powershell
cd backend
.\mvnw.cmd test
```

### Verified Test Results
```text
[INFO] Results: Tests run: 92, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

---

## 6. Gemini API Setup (Optional)

To enable the multilingual AI voice assistant with Google Gemini:
1. Obtain an API key from Google AI Studio: [https://aistudio.google.com/](https://aistudio.google.com/)
2. Set the environment variable in your terminal before running:
   ```powershell
   $env:GEMINI_API_KEY="your_api_key_here"
   $env:GEMINI_MODEL="gemini-3.5-flash-lite"  # Optional, defaults to gemini-3.5-flash-lite
   ```
3. Alternatively, for Docker Compose on Windows PowerShell:
   ```powershell
   $env:GEMINI_API_KEY="your_api_key_here"
   docker compose up --build
   ```
*Note: If the key is not set, the platform starts and runs normally. Core Khata, transaction recording, customer management, and reports function completely without an API key, while the voice modal displays an informational configuration message without crashing.*
