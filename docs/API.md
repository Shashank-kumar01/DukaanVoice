# DukaanVoice REST API Documentation

Base URL: `http://localhost:8080/api`

## Authentication Header
Protected endpoints require a JWT token in the Authorization header:
```
Authorization: Bearer <jwt_token>
```

---

## 1. Authentication Endpoints

### Register Shopkeeper
- **Endpoint**: `POST /auth/register`
- **Access**: Public
- **Request Body**:
```json
{
  "email": "ramesh.kirana@example.com",
  "password": "Password@123",
  "fullName": "Ramesh Kumar",
  "businessName": "Ramesh Kirana Store",
  "phoneNumber": "+91 98765 43210",
  "preferredLanguage": "hi"
}
```
- **Response**: `201 Created`
```json
{
  "token": "eyJhbGciOi...",
  "tokenType": "Bearer",
  "expiresInMs": 86400000,
  "user": {
    "id": 1,
    "email": "ramesh.kirana@example.com",
    "fullName": "Ramesh Kumar",
    "businessName": "Ramesh Kirana Store",
    "phoneNumber": "+91 98765 43210",
    "preferredLanguage": "hi",
    "createdAt": "2026-11-22T20:30:00"
  }
}
```

### Login
- **Endpoint**: `POST /auth/login`
- **Access**: Public
- **Request Body**:
```json
{
  "email": "ramesh.kirana@example.com",
  "password": "Password@123"
}
```
- **Response**: `200 OK` (returns AuthResponse)

### Current User Profile
- **Endpoint**: `GET /auth/me`
- **Access**: Authenticated

---

## 2. Customer Management

### List Customers
- **Endpoint**: `GET /customers`
- **Query Params**: `search` (optional search keyword by name or phone)
- **Response**: `200 OK`
```json
[
  {
    "id": 1,
    "name": "Priya Sharma",
    "phoneNumber": "+91 98234 56789",
    "address": "Gali No. 3, Delhi",
    "notes": "Regular buyer",
    "outstandingBalance": 420.00,
    "totalCreditGiven": 920.00,
    "totalPaymentReceived": 500.00,
    "transactionCount": 3,
    "lastTransactionDate": "2026-11-21T18:30:00",
    "createdAt": "2026-11-15T10:00:00"
  }
]
```

### Create Customer
- **Endpoint**: `POST /customers`
- **Request Body**:
```json
{
  "name": "Amit Patel",
  "phoneNumber": "+91 98345 67890",
  "address": "Shop 7, Main Market",
  "notes": "Pays weekly"
}
```
- **Response**: `201 Created`

### Customer Details & Balance
- **Endpoint**: `GET /customers/{id}`
- **Response**: `200 OK` (CustomerSummaryResponse with computed balance)

### Update Customer
- **Endpoint**: `PUT /customers/{id}`
- **Request Body**: Same fields as create
- **Response**: `200 OK`

### Delete Customer
- **Endpoint**: `DELETE /customers/{id}`
- **Response**: `204 No Content`

---

## 3. Ledger Transactions (Udhaar & Jama)

### Record Transaction
- **Endpoint**: `POST /ledger/entries`
- **Request Body**:
```json
{
  "customerId": 1,
  "entryType": "CREDIT_GIVEN",
  "amount": 540.00,
  "notes": "5kg Atta + 1L Mustard Oil",
  "transactionDate": "2026-11-22T19:00:00",
  "idempotencyKey": "TXN-AUTO-928172"
}
```
*Note: `entryType` can be `CREDIT_GIVEN` (Udhaar) or `PAYMENT_RECEIVED` (Jama). Amount must be > 0.*
- **Response**: `201 Created`

### Customer Ledger History
- **Endpoint**: `GET /ledger/customers/{customerId}/entries`
- **Response**: `200 OK` (List of entries ordered newest first)

---

## 4. Expenses Management

### List Expenses
- **Endpoint**: `GET /expenses`
- **Query Params**: `startDate` (`YYYY-MM-DD`), `endDate` (`YYYY-MM-DD`)
- **Response**: `200 OK`

### Record Expense
- **Endpoint**: `POST /expenses`
- **Request Body**:
```json
{
  "categoryId": 1,
  "amount": 4200.00,
  "description": "Basmati rice wholesale stock purchase",
  "paymentMode": "UPI",
  "expenseDate": "2026-11-22"
}
```
- **Response**: `201 Created`

### Delete Expense
- **Endpoint**: `DELETE /expenses/{id}`
- **Response**: `204 No Content`

### Expense Categories
- **Endpoint**: `GET /expenses/categories`
- **Endpoint**: `POST /expenses/categories`

---

## 5. Dashboard & Reports

### Dashboard Overview Statistics
- **Endpoint**: `GET /dashboard/stats`
- **Response**: `200 OK`
```json
{
  "totalReceivable": 2190.00,
  "totalPayable": 0.00,
  "totalCustomers": 4,
  "customersWithDuesCount": 3,
  "todayCreditGiven": 0.00,
  "todayPaymentReceived": 250.00,
  "todayExpenses": 4320.00,
  "todayNetCashflow": -4070.00,
  "recentTransactions": [...],
  "topDebtors": [...]
}
```

### Daily Business Summary (Aaj Ka Karobar)
- **Endpoint**: `GET /reports/daily`
- **Query Params**: `date` (`YYYY-MM-DD`, defaults to today)
- **Response**: `200 OK`
```json
{
  "date": "2026-11-22",
  "creditGiven": 0.00,
  "creditGivenCount": 0,
  "paymentReceived": 250.00,
  "paymentReceivedCount": 1,
  "expenses": 4320.00,
  "expensesCount": 2,
  "netCashflow": -4070.00,
  "activeCustomersCount": 1
}
```

---

## 6. Voice Assistant (Phase 2)

### Interpret Voice Command
- **Endpoint**: `POST /voice/interpret`
- **Access**: Protected (Bearer JWT)
- **Request Body**:
```json
{
  "transcript": "रमेश को 250 का उधार दिया",
  "language": "hi-IN"
}
```
- **Response**: `200 OK`
```json
{
  "status": "SUCCESS",
  "intent": "RECORD_CREDIT",
  "extractedCustomerName": "रमेश",
  "resolvedCustomer": {
    "id": 1,
    "name": "Ramesh Kumar",
    "phoneNumber": "+91 98765 43210",
    "currentBalance": 420.00
  },
  "candidateCustomers": [],
  "amount": 250.00,
  "categoryName": null,
  "description": null,
  "notes": null,
  "rawTranscript": "रमेश को 250 का उधार दिया",
  "message": "Review and confirm Credit given (Udhaar) of ₹250.00 for Ramesh Kumar",
  "requiresConfirmation": true,
  "requiresDisambiguation": false,
  "missingAmount": false
}
```

*When Spoken Customer Matches Multiple Records:*
```json
{
  "status": "AMBIGUOUS_CUSTOMER",
  "intent": "RECORD_CREDIT",
  "extractedCustomerName": "Ramesh",
  "resolvedCustomer": null,
  "candidateCustomers": [
    { "id": 1, "name": "Ramesh Kumar", "phoneNumber": "9812345678", "currentBalance": 420.00 },
    { "id": 4, "name": "Ramesh Yadav", "phoneNumber": "9898765432", "currentBalance": 0.00 }
  ],
  "amount": 250.00,
  "message": "Multiple customers match 'Ramesh'. Please select the intended customer.",
  "requiresConfirmation": true,
  "requiresDisambiguation": true,
  "missingAmount": false
}
```
