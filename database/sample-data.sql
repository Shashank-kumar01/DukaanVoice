-- =============================================================================
-- DukaanVoice Sample Development Data
-- Passwords for sample users: 'Password@123'
-- BCrypt Hash: $2a$10$GOsmP7DLs6nixX9D/XUzB.sz.8ZHCQYLc2eFueNimyMko8tpdjkPK
-- =============================================================================

USE dukaanvoice_db;

-- Clear previous sample data in order of dependencies (if desired during reset)
-- SET FOREIGN_KEY_CHECKS = 0;
-- TRUNCATE TABLE expenses;
-- TRUNCATE TABLE ledger_entries;
-- TRUNCATE TABLE categories;
-- TRUNCATE TABLE customers;
-- TRUNCATE TABLE users;
-- SET FOREIGN_KEY_CHECKS = 1;

-- 1. Insert Sample Shopkeepers (Users)
-- User 1: Ramesh Kumar (Kirana store owner in Chandni Chowk, Delhi)
-- User 2: Suresh Verma (General store in Sector 18, Noida) - for multi-tenancy verification
INSERT INTO users (id, email, password_hash, full_name, business_name, phone_number, preferred_language, created_at, updated_at)
VALUES 
(1, 'ramesh.kirana@example.com', '$2a$10$GOsmP7DLs6nixX9D/XUzB.sz.8ZHCQYLc2eFueNimyMko8tpdjkPK', 'Ramesh Kumar', 'Ramesh Kirana Store', '+91 98765 43210', 'hi', NOW(), NOW()),
(2, 'suresh.store@example.com', '$2a$10$GOsmP7DLs6nixX9D/XUzB.sz.8ZHCQYLc2eFueNimyMko8tpdjkPK', 'Suresh Verma', 'Verma Daily Needs', '+91 98111 22334', 'en', NOW(), NOW())
ON DUPLICATE KEY UPDATE email=VALUES(email);

-- 2. Insert Common & User Categories
INSERT INTO categories (id, user_id, name, type, created_at) VALUES
(1, 1, 'Wholesale Stock / Maal', 'EXPENSE', NOW()),
(2, 1, 'Shop Rent / Kiraya', 'EXPENSE', NOW()),
(3, 1, 'Electricity & Utilities', 'EXPENSE', NOW()),
(4, 1, 'Tea & Refreshments / Chai Paani', 'EXPENSE', NOW()),
(5, 1, 'Packaging & Bags', 'EXPENSE', NOW()),
(6, 2, 'Inventory Purchase', 'EXPENSE', NOW()),
(7, 2, 'Shop Rent', 'EXPENSE', NOW())
ON DUPLICATE KEY UPDATE name=VALUES(name);

-- 3. Insert Customers for Ramesh Kirana (User 1)
INSERT INTO customers (id, user_id, name, phone_number, address, notes, created_at, updated_at) VALUES
(1, 1, 'Priya Sharma', '+91 98234 56789', 'House 42, Gali No. 3, Near Shiv Mandir', 'Regular monthly buyer; prefers paying on 1st of month', NOW(), NOW()),
(2, 1, 'Amit Patel', '+91 98345 67890', 'Shop 7, Main Market, Chandni Chowk', 'Daily milk and bread customer; pays weekly', NOW(), NOW()),
(3, 1, 'Sunita Devi', '+91 98456 78901', 'Flat 102, Shanti Apartments', 'Buys household spices, pulses, and oil', NOW(), NOW()),
(4, 1, 'Rajesh Gupta', '+91 98567 89012', 'Corner Tea Stall', 'Tea stall owner; settles account every weekend', NOW(), NOW()),
-- Customer for Suresh (User 2) to test multi-tenancy isolation
(5, 2, 'Vikram Singh', '+91 98678 90123', 'A-45, Sector 18, Noida', 'Office supplies and snacks customer', NOW(), NOW())
ON DUPLICATE KEY UPDATE name=VALUES(name);

-- 4. Insert Ledger Entries for Ramesh's Customers (User 1)
-- Customer 1: Priya Sharma (Net balance: 540 + 380 - 500 = 420.00 outstanding)
INSERT INTO ledger_entries (id, user_id, customer_id, entry_type, amount, notes, transaction_date, idempotency_key, created_at, updated_at) VALUES
(1, 1, 1, 'CREDIT_GIVEN', 540.00, '5kg Aashirvaad Atta + 1L Fortune Mustard Oil', DATE_SUB(NOW(), INTERVAL 5 DAY), 'IDEMP-RAMESH-001', DATE_SUB(NOW(), INTERVAL 5 DAY), NOW()),
(2, 1, 1, 'CREDIT_GIVEN', 380.00, 'Toor Dal 1kg, Sugar 2kg, Tata Salt 1 packet', DATE_SUB(NOW(), INTERVAL 3 DAY), 'IDEMP-RAMESH-002', DATE_SUB(NOW(), INTERVAL 3 DAY), NOW()),
(3, 1, 1, 'PAYMENT_RECEIVED', 500.00, 'Received via GooglePay UPI', DATE_SUB(NOW(), INTERVAL 1 DAY), 'IDEMP-RAMESH-003', DATE_SUB(NOW(), INTERVAL 1 DAY), NOW()),

-- Customer 2: Amit Patel (Net balance: 250 - 250 = 0.00 settled)
(4, 1, 2, 'CREDIT_GIVEN', 250.00, 'Amul Gold Milk 3L + Bread + Butter', DATE_SUB(NOW(), INTERVAL 2 DAY), 'IDEMP-RAMESH-004', DATE_SUB(NOW(), INTERVAL 2 DAY), NOW()),
(5, 1, 2, 'PAYMENT_RECEIVED', 250.00, 'Cash paid at counter - settled', NOW(), 'IDEMP-RAMESH-005', NOW(), NOW()),

-- Customer 3: Sunita Devi (Net balance: 1450.00 outstanding)
(6, 1, 3, 'CREDIT_GIVEN', 1450.00, 'Monthly Ration Kit: Rice 10kg, Pulses, Spices', DATE_SUB(NOW(), INTERVAL 4 DAY), 'IDEMP-RAMESH-006', DATE_SUB(NOW(), INTERVAL 4 DAY), NOW()),

-- Customer 4: Rajesh Gupta (Net balance: 620 - 300 = 320.00 outstanding)
(7, 1, 4, 'CREDIT_GIVEN', 620.00, 'Wagh Bakri Tea 2kg + Sugar 5kg', DATE_SUB(NOW(), INTERVAL 3 DAY), 'IDEMP-RAMESH-007', DATE_SUB(NOW(), INTERVAL 3 DAY), NOW()),
(8, 1, 4, 'PAYMENT_RECEIVED', 300.00, 'Partial cash payment', DATE_SUB(NOW(), INTERVAL 1 DAY), 'IDEMP-RAMESH-008', DATE_SUB(NOW(), INTERVAL 1 DAY), NOW()),

-- Customer 5: Vikram Singh under Suresh (User 2)
(9, 2, 5, 'CREDIT_GIVEN', 850.00, 'Stationery and biscuits', DATE_SUB(NOW(), INTERVAL 2 DAY), 'IDEMP-SURESH-001', DATE_SUB(NOW(), INTERVAL 2 DAY), NOW())
ON DUPLICATE KEY UPDATE amount=VALUES(amount);

-- 5. Insert Daily Expenses for Ramesh (User 1)
INSERT INTO expenses (id, user_id, category_id, amount, description, payment_mode, expense_date, created_at, updated_at) VALUES
(1, 1, 1, 4200.00, 'Khari Baoli wholesale market - Basmati rice & oil tins', 'UPI', CURRENT_DATE(), NOW(), NOW()),
(2, 1, 4, 120.00, 'Chai and samosa for shop helper and delivery boy', 'CASH', CURRENT_DATE(), NOW(), NOW()),
(3, 1, 5, 250.00, 'Plastic & cloth carry bags bundle', 'CASH', DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), NOW(), NOW()),
(4, 1, 3, 1150.00, 'BSES Yamuna electricity bill for shop', 'UPI', DATE_SUB(CURRENT_DATE(), INTERVAL 2 DAY), NOW(), NOW())
ON DUPLICATE KEY UPDATE amount=VALUES(amount);
