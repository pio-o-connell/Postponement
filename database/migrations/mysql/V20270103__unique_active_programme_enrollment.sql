-- Stop writers and resolve duplicate active enrolments before applying.
-- MySQL DDL is not transactional; inspect the schema if this migration fails.
ALTER TABLE programme_enrollment
  ADD COLUMN Active_Enrollment tinyint GENERATED ALWAYS AS
    (CASE WHEN UPPER(Enrollment_Status) = 'ACTIVE' THEN 1 ELSE NULL END) STORED,
  ADD UNIQUE KEY uk_active_programme_enrollment (Student_ID, Programme_ID, Active_Enrollment);
