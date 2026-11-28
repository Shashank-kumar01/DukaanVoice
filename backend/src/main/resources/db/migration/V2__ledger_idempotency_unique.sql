-- =============================================================================
-- DukaanVoice Flyway Migration V2: Ledger Idempotency Unique Constraint
-- =============================================================================

-- Ensure (user_id, idempotency_key) is strictly unique per shopkeeper
-- Note: In MySQL InnoDB, rows where idempotency_key is NULL are permitted to coexist.
ALTER TABLE ledger_entries DROP INDEX idx_ledger_idempotency;

ALTER TABLE ledger_entries ADD CONSTRAINT uq_ledger_user_idempotency UNIQUE (user_id, idempotency_key);
