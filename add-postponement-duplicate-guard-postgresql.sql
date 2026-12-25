-- Apply once to a PostgreSQL database after backing it up and resolving existing
-- pending conflicts. Run during a maintenance window, with all writers stopped.
-- This script does not delete or change existing application records.
BEGIN;

LOCK TABLE postponements IN SHARE ROW EXCLUSIVE MODE;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM postponements a
        JOIN postponements b ON a.Student_ID = b.Student_ID AND a.Pos_ID < b.Pos_ID
        WHERE upper(a.Approved) = 'FALSE' AND a.Archived_At IS NULL
          AND upper(b.Approved) = 'FALSE' AND b.Archived_At IS NULL
          AND NOT (a.Group_ID IS NOT NULL AND b.Group_ID IS NOT NULL AND a.Group_ID = b.Group_ID)
          AND (a.Module_ID = b.Module_ID OR
              (a.Programme_ID = b.Programme_ID AND
                  (a.Group_ID IS NOT NULL OR b.Group_ID IS NOT NULL OR
                   upper(a.Application_Type) = 'PROGRAMME' OR upper(b.Application_Type) = 'PROGRAMME')))
    ) THEN
        RAISE EXCEPTION 'Existing pending postponements conflict; resolve them before installing the guard';
    END IF;
END;
$$;

CREATE TABLE postponement_submission_guard (
    Student_ID varchar(10) COLLATE postponement_identifier_ci PRIMARY KEY
        REFERENCES student(Student_ID) ON DELETE CASCADE ON UPDATE CASCADE,
    Revision boolean NOT NULL
);

CREATE FUNCTION guard_pending_postponement() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    old_pos_id integer;
    old_student_id varchar(10);
BEGIN
    IF upper(NEW.Approved) <> 'FALSE' OR NEW.Archived_At IS NOT NULL THEN
        RETURN NEW;
    END IF;

    IF TG_OP = 'UPDATE' THEN
        old_pos_id := OLD.Pos_ID;
        old_student_id := OLD.Student_ID;
    END IF;

    PERFORM 1 FROM student WHERE Student_ID = NEW.Student_ID FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Student does not exist' USING ERRCODE = 'foreign_key_violation';
    END IF;

    INSERT INTO postponement_submission_guard (Student_ID, Revision)
        VALUES (NEW.Student_ID, true)
        ON CONFLICT (Student_ID) DO UPDATE
        SET Revision = NOT postponement_submission_guard.Revision;

    IF EXISTS (
        SELECT 1 FROM postponements p
        WHERE p.Student_ID = NEW.Student_ID AND upper(p.Approved) = 'FALSE' AND p.Archived_At IS NULL
          AND (old_pos_id IS NULL OR p.Pos_ID <> old_pos_id OR p.Student_ID <> old_student_id)
          AND NOT (p.Group_ID IS NOT NULL AND NEW.Group_ID IS NOT NULL AND p.Group_ID = NEW.Group_ID)
          AND (p.Module_ID = NEW.Module_ID OR
              (p.Programme_ID = NEW.Programme_ID AND
                  (p.Group_ID IS NOT NULL OR NEW.Group_ID IS NOT NULL OR
                   upper(p.Application_Type) = 'PROGRAMME' OR upper(NEW.Application_Type) = 'PROGRAMME')))
    ) THEN
        RAISE EXCEPTION 'A conflicting pending postponement already exists'
            USING ERRCODE = 'unique_violation', CONSTRAINT = 'postponement_pending_guard';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER postponement_pending_guard
    BEFORE INSERT OR UPDATE OF Student_ID, Module_ID, Programme_ID, Approved, Archived_At, Group_ID, Application_Type
    ON postponements FOR EACH ROW EXECUTE FUNCTION guard_pending_postponement();

COMMIT;
