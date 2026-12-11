-- PostgreSQL 17. Apply after the existing Studio/story-builder schema is present,
-- with backend writers stopped. No backfill: a draft is never implicitly published.
BEGIN;

CREATE TABLE IF NOT EXISTS published_story_versions (
    id uuid PRIMARY KEY,
    experience_id uuid NOT NULL,
    version_number integer NOT NULL CHECK (version_number > 0),
    published_at timestamp(6) with time zone NOT NULL,
    title varchar(160) NOT NULL,
    summary varchar(280),
    theme varchar(80),
    estimated_minutes integer,
    snapshot text NOT NULL,
    CONSTRAINT fk_story_version_experience FOREIGN KEY (experience_id) REFERENCES experiences (id),
    CONSTRAINT uk_story_version_number UNIQUE (experience_id, version_number)
);

CREATE TABLE IF NOT EXISTS published_story_media (
    version_id uuid NOT NULL,
    media_asset_id uuid NOT NULL,
    PRIMARY KEY (version_id, media_asset_id),
    CONSTRAINT fk_published_media_version FOREIGN KEY (version_id) REFERENCES published_story_versions (id),
    CONSTRAINT fk_published_media_asset FOREIGN KEY (media_asset_id) REFERENCES media_assets (id)
);

CREATE INDEX IF NOT EXISTS idx_published_media_asset ON published_story_media (media_asset_id);

CREATE OR REPLACE FUNCTION morality_reject_immutable_change() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Published versions and uploaded media cannot be overwritten'
        USING ERRCODE = '23514';
END;
$$;

CREATE OR REPLACE TRIGGER protect_published_story_version
    BEFORE UPDATE OR DELETE ON published_story_versions
    FOR EACH ROW EXECUTE FUNCTION morality_reject_immutable_change();

CREATE OR REPLACE TRIGGER protect_published_story_media
    BEFORE UPDATE OR DELETE ON published_story_media
    FOR EACH ROW EXECUTE FUNCTION morality_reject_immutable_change();

-- No in-place asset updates, even for drafts. Replacement always creates a new storage key.
CREATE OR REPLACE TRIGGER protect_media_asset_updates
    BEFORE UPDATE ON media_assets
    FOR EACH ROW EXECUTE FUNCTION morality_reject_immutable_change();

COMMIT;
