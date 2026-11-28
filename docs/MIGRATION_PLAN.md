# DukaanVoice — Frontend Migration Plan (React to Vanilla HTML5/CSS3/JS)

**Tagline**: *"Your business. Your language. Just speak."*

## 1. Migration Objective
Migrate the DukaanVoice frontend from React.js + Vite to modern, vanilla HTML5, CSS3, and ES6+ JavaScript modules using the browser native **Fetch API**, while strictly preserving:
- All business functionality, routes, and user workflows.
- JWT-based authentication and protected page guards.
- Dynamic customer balance calculations (Udhaar vs Jama).
- Responsive mobile-first design and accessibility for Indian shopkeepers.
- English / Hindi language toggle.
- Full Spring Boot backend, database scripts, and test suite.

---

## 2. Component & Module Mapping

| Original React Component / File | Replacement Vanilla File | Purpose / Role |
| :--- | :--- | :--- |
| `src/api/axiosClient.js` & `src/api/index.js` | `js/api.js` | Native Fetch API client with Bearer token injection, JSON serialization, and 401 handling |
| `src/context/AuthContext.jsx` | `js/auth.js` | Session state, token storage, `login`, `register`, `logout`, `requireAuth()` route guard |
| `src/context/LanguageContext.jsx` | `js/i18n.js` | Multilingual dictionary (EN/HI), `t(key)` translator, automatic `data-i18n` binding |
| `src/utils/formatters.js` | `js/formatters.js` | INR Currency (`₹1,250.00`) and Indian date formatters |
| `src/components/Navbar.jsx` & `BottomNav.jsx` | `js/nav.js` | Universal reusable navigation headers, shop name badge, and mobile bottom bar |
| `src/components/TransactionModal.jsx` | `js/modals.js` | Reusable modal for Udhaar / Jama with idempotency and quick chips |
| `src/components/AddExpenseModal.jsx` | `js/modals.js` | Reusable modal for shop expense tracking |
| `src/pages/Login.jsx` | `login.html` & `js/login.js` | Shopkeeper authentication page with demo auto-fill |
| `src/pages/Register.jsx` | `register.html` & `js/register.js` | New shopkeeper registration page |
| `src/pages/Dashboard.jsx` | `index.html` & `js/dashboard.js` | Primary KPI dashboard, today's cashflow, debtor list |
| `src/pages/Customers.jsx` | `customers.html` & `js/customers.js` | Customer khata list with search & balance status badges |
| `src/pages/AddCustomer.jsx` | `add-customer.html` & `js/add-customer.js` | New customer creation form |
| `src/pages/CustomerDetails.jsx` | `customer-details.html` & `js/customer-details.js` | Customer balance card, breakdown, and full ledger history |
| `src/pages/AddTransaction.jsx` | `add-transaction.html` & `js/add-transaction.js` | Standalone transaction recording page |
| `src/pages/Expenses.jsx` | `expenses.html` & `js/expenses.js` | Operational expenses list with date filters |
| `src/pages/Reports.jsx` | `reports.html` & `js/reports.js` | Daily summary and net cash balance report |
| `src/index.css` | `css/style.css` | Complete mobile-first design system |

---

## 3. Serving Strategy
The vanilla frontend will be placed in `backend/src/main/resources/static/` and mirrored in `frontend/`.
Spring Boot will serve static assets directly at `http://localhost:8080/`, eliminating the need for a separate Node development server in production or local evaluation.
