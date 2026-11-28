-- =============================================================================
-- DukaanVoice Flyway Migration V4: Customer Archival & Financial Ledger Protection
-- =============================================================================

-- 1. Add archival flags to customers table for safe soft-deletion
ALTER TABLE customers ADD COLUMN is_archived BOOLEAN NOT NULL DEFAULT FALSE AFTER notes;
ALTER TABLE customers ADD COLUMN archived_at TIMESTAMP NULL AFTER is_archived;

CREATE INDEX idx_customers_user_archived ON customers (user_id, is_archived);

-- 2. Protect financial history: prevent cascade deletion of ledger entries if a customer is ever deleted
ALTER TABLE ledger_entries DROP FOREIGN KEY fk_ledger_customer;
ALTER TABLE ledger_entries ADD CONSTRAINT fk_ledger_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE RESTRICT;
