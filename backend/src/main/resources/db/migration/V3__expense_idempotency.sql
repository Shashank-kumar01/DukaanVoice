-- =============================================================================
-- DukaanVoice Flyway Migration V3: Expense Idempotency Column & Unique Constraint
-- =============================================================================

ALTER TABLE expenses ADD COLUMN idempotency_key VARCHAR(64) NULL AFTER expense_date;

ALTER TABLE expenses ADD CONSTRAINT uq_expenses_user_idempotency UNIQUE (user_id, idempotency_key);
