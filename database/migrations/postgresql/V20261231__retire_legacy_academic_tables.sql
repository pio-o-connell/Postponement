-- Normalised academic model, stage 7b (PostgreSQL): retire the legacy academic tables.
-- Back up first, and rehearse on a copy. Apply after V20261228-V20261230. Safe to re-run.
--
-- Drops registration, modules, semester, programme and the temporary migration_programme_map, plus the
-- postponements Module_ID trigger and its foreign key to programme. postponements.Programme_ID, Module_ID and CRN,
-- and programme_application.Programme_ID, stay as historical snapshot columns.
--
-- Nothing is dropped unless every legacy module CRN has a module_offering and every legacy registration has a
-- module_registration. Otherwise the transaction raises an exception listing the counts and changes nothing.

BEGIN;

DO $$
DECLARE
    unmapped_modules integer := 0;
    unmapped_registrations integer := 0;
BEGIN
    IF to_regclass('modules') IS NOT NULL THEN
        SELECT COUNT(*) INTO unmapped_modules FROM modules m
        LEFT JOIN module_offering o ON o.CRN = m.CRN WHERE o.Offering_ID IS NULL;
    END IF;
    IF to_regclass('registration') IS NOT NULL THEN
        SELECT COUNT(*) INTO unmapped_registrations FROM registration r
        LEFT JOIN module_offering o ON o.CRN = r.CRN
        LEFT JOIN programme_enrollment e ON e.Student_ID = r.Student_ID
        LEFT JOIN module_registration mr ON mr.Enrollment_ID = e.Enrollment_ID AND mr.Offering_ID = o.Offering_ID
        WHERE mr.Registration_ID IS NULL;
    END IF;
    IF unmapped_modules > 0 OR unmapped_registrations > 0 THEN
        RAISE EXCEPTION 'Reconcile first: % legacy module(s) have no module_offering and % legacy registration(s) have no module_registration',
            unmapped_modules, unmapped_registrations;
    END IF;
END $$;

DROP TRIGGER IF EXISTS postponements_module_reference ON postponements;
DROP FUNCTION IF EXISTS check_postponement_module();
ALTER TABLE postponements DROP CONSTRAINT IF EXISTS postponements_programme_id_fkey;

DROP TABLE IF EXISTS registration;
DROP TABLE IF EXISTS modules;
DROP TABLE IF EXISTS semester;
DROP TABLE IF EXISTS programme;
DROP TABLE IF EXISTS migration_programme_map;

COMMIT;
