-- Apply once to an existing MySQL or PostgreSQL database before deploying this version.
-- Back up the database and verify that the Version column does not already exist first.
ALTER TABLE postponements ADD COLUMN Version bigint NOT NULL DEFAULT 0;
