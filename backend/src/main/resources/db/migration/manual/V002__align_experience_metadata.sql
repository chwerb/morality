-- Manual, repeatable PostgreSQL migration. No Flyway runner is configured.
-- Stop backend writers, back up the database, then run with psql -v ON_ERROR_STOP=1.
-- Additive only: legacy descriptions, relationships, UUIDs and timestamps are unchanged.
BEGIN;

ALTER TABLE experiences ADD COLUMN IF NOT EXISTS summary varchar(280);
ALTER TABLE experiences ADD COLUMN IF NOT EXISTS theme varchar(80);
ALTER TABLE experiences ADD COLUMN IF NOT EXISTS estimated_minutes integer;
ALTER TABLE experiences ADD COLUMN IF NOT EXISTS status varchar(20) DEFAULT 'DRAFT';
UPDATE experiences SET status = 'DRAFT' WHERE status IS NULL;
ALTER TABLE experiences ALTER COLUMN status SET DEFAULT 'DRAFT';
ALTER TABLE experiences ALTER COLUMN status SET NOT NULL;

-- SUPPORTING is the existing Studio form default, not an inferred historical story role.
ALTER TABLE characters ADD COLUMN IF NOT EXISTS role varchar(20) DEFAULT 'SUPPORTING';
UPDATE characters SET role = 'SUPPORTING' WHERE role IS NULL;
ALTER TABLE characters ALTER COLUMN role SET DEFAULT 'SUPPORTING';
ALTER TABLE characters ALTER COLUMN role SET NOT NULL;

-- Unknown metadata stays NULL. No scene-count column or fabricated scene rows are added.
COMMIT;
