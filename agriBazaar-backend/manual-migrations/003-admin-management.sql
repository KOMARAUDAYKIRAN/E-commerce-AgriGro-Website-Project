-- Apply once after 001 and 002. Back up and verify on a staging copy first.
-- PRECHECK: this query must return zero rows before applying migration.
-- SELECT username, COUNT(*) FROM users GROUP BY username HAVING COUNT(*) > 1;
-- Resolve any duplicates through an approved account recovery process; do not delete accounts.
ALTER TABLE users
    ADD CONSTRAINT uk_users_username UNIQUE (username),
    ADD COLUMN blocked BIT NOT NULL DEFAULT b'0',
    ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0;

UPDATE users SET role = 'BUYER' WHERE role IS NULL OR TRIM(role) = '';

ALTER TABLE product ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
