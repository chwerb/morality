-- PostgreSQL 17. Apply after V003 with backend writers stopped.
BEGIN;

CREATE TABLE IF NOT EXISTS narrative_sessions (
    id uuid PRIMARY KEY,
    owner_id uuid NOT NULL,
    version_id uuid NOT NULL,
    current_scene_id uuid NOT NULL,
    visit_number bigint NOT NULL,
    started_at timestamp(6) with time zone NOT NULL,
    updated_at timestamp(6) with time zone NOT NULL,
    completed_at timestamp(6) with time zone,
    CONSTRAINT fk_narrative_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_narrative_version FOREIGN KEY (version_id) REFERENCES published_story_versions (id)
);

CREATE INDEX IF NOT EXISTS idx_narrative_owner_updated
    ON narrative_sessions (owner_id, updated_at, id);

-- Scene and choice UUIDs refer to values in the session's immutable version, not to draft tables.
CREATE TABLE IF NOT EXISTS narrative_scene_visits (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL,
    visit_number bigint NOT NULL,
    scene_id uuid NOT NULL,
    visited_at timestamp(6) with time zone NOT NULL,
    choice_id uuid,
    decided_at timestamp(6) with time zone,
    CONSTRAINT fk_narrative_visit_session FOREIGN KEY (session_id) REFERENCES narrative_sessions (id),
    CONSTRAINT uk_narrative_visit_number UNIQUE (session_id, visit_number)
);

-- Add checks even if Hibernate initialized the tables first.
ALTER TABLE narrative_sessions DROP CONSTRAINT IF EXISTS ck_narrative_session_visit_number;
ALTER TABLE narrative_sessions ADD CONSTRAINT ck_narrative_session_visit_number CHECK (visit_number > 0);
ALTER TABLE narrative_scene_visits DROP CONSTRAINT IF EXISTS ck_narrative_visit_decision;
ALTER TABLE narrative_scene_visits ADD CONSTRAINT ck_narrative_visit_decision
    CHECK (visit_number > 0 AND (choice_id IS NULL) = (decided_at IS NULL));

COMMIT;
