-- Normalised academic model, stage 7a (MySQL): referential integrity from the legacy tables to the new offerings.
-- Back up first. Apply after V20261228 and V20261229. Safe to re-run.
--
-- registration.CRN and postponements.CRN already hold the CRN of a module offering (the application keeps the
-- legacy `modules` row and the new `module_offering` row in step by CRN). These foreign keys make the database
-- reject a CRN that is not a real offering. The legacy foreign keys stay until the Stage 7b cutover.
--
-- Each key is added only when no row would violate it. If rows would violate it, the key is skipped and the
-- offending rows are listed instead: fix them (see database/validation/mysql-normalisation-validation.sql, B4-B6)
-- and run this file again.

SET @orphan_registrations = (SELECT COUNT(*) FROM `registration` r
  LEFT JOIN `module_offering` o ON o.`CRN` = r.`CRN` WHERE o.`Offering_ID` IS NULL);
SET @has_registration_fk = (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'registration' AND CONSTRAINT_NAME = 'fk_registration_offering');
SET @sql = IF(@has_registration_fk > 0, 'SELECT ''fk_registration_offering already exists'' AS info',
  IF(@orphan_registrations > 0,
    'SELECT CONCAT(''SKIPPED fk_registration_offering: '', @orphan_registrations, '' registration row(s) have a CRN with no module_offering'') AS warning',
    'ALTER TABLE `registration` ADD CONSTRAINT `fk_registration_offering` FOREIGN KEY (`CRN`) REFERENCES `module_offering` (`CRN`) ON DELETE RESTRICT ON UPDATE CASCADE'));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- A postponement without a CRN (older rows) is allowed; only a recorded CRN must be a real offering.
SET @orphan_postponements = (SELECT COUNT(*) FROM `postponements` p
  LEFT JOIN `module_offering` o ON o.`CRN` = p.`CRN` WHERE p.`CRN` IS NOT NULL AND o.`Offering_ID` IS NULL);
SET @has_postponement_fk = (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'postponements' AND CONSTRAINT_NAME = 'fk_postponements_offering');
SET @sql = IF(@has_postponement_fk > 0, 'SELECT ''fk_postponements_offering already exists'' AS info',
  IF(@orphan_postponements > 0,
    'SELECT CONCAT(''SKIPPED fk_postponements_offering: '', @orphan_postponements, '' postponement row(s) have a CRN with no module_offering'') AS warning',
    'ALTER TABLE `postponements` ADD CONSTRAINT `fk_postponements_offering` FOREIGN KEY (`CRN`) REFERENCES `module_offering` (`CRN`) ON DELETE RESTRICT ON UPDATE CASCADE'));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
