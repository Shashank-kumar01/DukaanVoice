# DukaanVoice Architecture & Security Blueprint

**Tagline**: *"Your business. Your language. Just speak."*

---

## 1. Architectural Principles

DukaanVoice is architected as a modular, production-minded full-stack monolith tailored to small Indian kirana traders and street vendors.

```
+--------------------------------------------------------------------------+
|                       React.js + Vite Frontend                           |
|  - Mobile-First Shopkeeper UI     - Multi-lingual (EN/HI ready)          |
|  - INR Currency Formatting        - Token Auto-Injection Interceptor     |
+--------------------------------------------------------------------------+
                                     |  REST API (JSON over HTTP)
                                     v
+--------------------------------------------------------------------------+
|                     Spring Boot 3.x Layered Backend                      |
|                                                                          |
|  [Controller]  REST endpoints (Auth, Customer, Ledger, Expense, Report)  |
|      |                                                                   |
|  [Security]    JWT Filter, BCrypt Hashing, SecurityContext Principal     |
|      |                                                                   |
|  [Service]     Business Rules, Validations, Balance Arithmetic           |
|      |                                                                   |
|  [Repository]  Spring Data JPA + Optimized SQL Projections               |
|      |                                                                   |
|  [Entity]      JPA Entities with Foreign Keys and Check Constraints      |
+--------------------------------------------------------------------------+
                                     |  JDBC
                                     v
+--------------------------------------------------------------------------+
|                         MySQL 8.0+ Relational DB                         |
|  - users, customers, categories, ledger_entries, expenses                |
|  - DECIMAL(12, 2) Monetary Columns                                       |
|  - Foreign Key Cascades & Query Optimization Indexes                     |
+--------------------------------------------------------------------------+
```

---

## 2. Multi-Tenant Data Isolation

Security is enforced at the service and data layer:

1. **Security Context Derivation**: The application **never** trusts client-provided user IDs. The current authenticated user is extracted directly from the verified JWT claim via `SecurityUtils.getCurrentUser()`.
2. **Tenant Scoping**: All database queries explicitly filter by the authenticated user (`WHERE e.user.id = :userId`).
3. **Information Disclosure Prevention**: Attempting to access another user's customer or transaction yields a `404 Not Found` rather than `403 Forbidden`, preventing resource enumeration attacks.

---

## 3. Financial Integrity & Balance Calculation

1. **Single Source of Truth**:
   The customer's outstanding balance is never updated arbitrarily. It is dynamically derived from the immutable ledger transaction stream:
   $$\text{Outstanding Balance} = \sum(\text{CREDIT\_GIVEN}) - \sum(\text{PAYMENT\_RECEIVED})$$
   - `> 0`: Customer owes money to shopkeeper (Udhaar baaki).
   - `= 0`: Account is settled (Hisaab barabar).
   - `< 0`: Customer has advance payment.

2. **Monetary Precision**:
   All monetary fields use `BigDecimal` in Java and `DECIMAL(12, 2)` in MySQL with explicit `RoundingMode.HALF_UP` to prevent floating-point discrepancies.

3. **Validation & Non-Negative Constraints**:
   Both database-level `CHECK (amount > 0)` constraints and Java `@DecimalMin("0.01")` annotations reject zero and negative financial entries.

4. **Idempotency**:
   Transactions accept a unique `idempotencyKey`. If a mobile device retries due to flaky network, the backend returns the existing entry instead of recording duplicate charges.
