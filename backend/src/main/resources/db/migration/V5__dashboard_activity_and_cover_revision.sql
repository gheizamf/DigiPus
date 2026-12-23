ALTER TABLE books ADD COLUMN cover_revision uuid;

CREATE INDEX loans_activity_started ON loans (started_at DESC, id DESC);
CREATE INDEX loans_activity_returned ON loans (returned_at) WHERE returned_at IS NOT NULL;
