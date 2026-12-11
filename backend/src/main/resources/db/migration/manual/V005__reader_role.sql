-- Expand the Hibernate-generated PostgreSQL check without modifying existing accounts.
BEGIN;
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('READER', 'WRITER'));
COMMIT;
