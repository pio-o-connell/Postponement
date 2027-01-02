-- Stop application writers and back up the database before applying this migration.
CREATE TABLE IF NOT EXISTS administrator_change_guard (
    guard_id smallint PRIMARY KEY,
    revision boolean NOT NULL DEFAULT false
);
INSERT INTO administrator_change_guard (guard_id, revision) VALUES (1, false)
ON CONFLICT (guard_id) DO NOTHING;
