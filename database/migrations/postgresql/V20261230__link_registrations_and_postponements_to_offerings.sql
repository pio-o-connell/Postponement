-- Normalised academic model, stage 7a (PostgreSQL): referential integrity from the legacy tables to the new offerings.
-- Back up first. Apply after V20261228 and V20261229. Safe to re-run.
--
-- registration.CRN and postponements.CRN already hold the CRN of a module offering. These foreign keys make the
-- database reject a CRN that is not a real offering. The legacy foreign keys stay until the Stage 7b cutover.
-- Each key is added only when no row would violate it; otherwise a NOTICE is raised and the key is skipped.
-- Fix the rows (see database/validation/postgresql-normalisation-validation.sql, B4-B6) and run this file again.

DO $$
DECLARE
    orphans integer;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_registration_offering') THEN
        SELECT COUNT(*) INTO orphans FROM registration r
        LEFT JOIN module_offering o ON o.CRN = r.CRN WHERE o.Offering_ID IS NULL;
        IF orphans = 0 THEN
            ALTER TABLE registration ADD CONSTRAINT fk_registration_offering
                FOREIGN KEY (CRN) REFERENCES module_offering (CRN) ON DELETE RESTRICT ON UPDATE CASCADE;
        ELSE
            RAISE NOTICE 'SKIPPED fk_registration_offering: % registration row(s) have a CRN with no module_offering', orphans;
        END IF;
    END IF;

    -- A postponement without a CRN (older rows) is allowed; only a recorded CRN must be a real offering.
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_postponements_offering') THEN
        SELECT COUNT(*) INTO orphans FROM postponements p
        LEFT JOIN module_offering o ON o.CRN = p.CRN WHERE p.CRN IS NOT NULL AND o.Offering_ID IS NULL;
        IF orphans = 0 THEN
            ALTER TABLE postponements ADD CONSTRAINT fk_postponements_offering
                FOREIGN KEY (CRN) REFERENCES module_offering (CRN) ON DELETE RESTRICT ON UPDATE CASCADE;
        ELSE
            RAISE NOTICE 'SKIPPED fk_postponements_offering: % postponement row(s) have a CRN with no module_offering', orphans;
        END IF;
    END IF;
END $$;
