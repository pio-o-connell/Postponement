-- Normalised academic model, stage 7b (MySQL): retire the legacy academic tables.
-- Back up first, and rehearse on a copy. Apply after V20261228-V20261230. Safe to re-run.
--
-- Drops `registration`, `modules`, `semester`, `programme` and the temporary `migration_programme_map`, and removes
-- the foreign keys from `postponements` to them. postponements.Programme_ID, Module_ID and CRN, and
-- programme_application.Programme_ID, stay as historical snapshot columns.
--
-- Nothing is dropped unless every legacy row is represented in the new model:
--   * every legacy module CRN has a module_offering;
--   * every legacy registration (student, CRN) has a module_registration;
-- Otherwise the script stops after listing what is missing. Fix those rows, then run it again.

SET @missing_offerings = (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'modules') ;
SET @sql = IF(@missing_offerings = 0, 'SELECT 0 INTO @unmapped_modules',
  'SELECT COUNT(*) INTO @unmapped_modules FROM `modules` m LEFT JOIN `module_offering` o ON o.`CRN` = m.`CRN` WHERE o.`Offering_ID` IS NULL');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @has_registration = (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'registration');
SET @sql = IF(@has_registration = 0, 'SELECT 0 INTO @unmapped_registrations',
  'SELECT COUNT(*) INTO @unmapped_registrations FROM `registration` r
     LEFT JOIN `module_offering` o ON o.`CRN` = r.`CRN`
     LEFT JOIN `programme_enrollment` e ON e.`Student_ID` = r.`Student_ID`
     LEFT JOIN `module_registration` mr ON mr.`Enrollment_ID` = e.`Enrollment_ID` AND mr.`Offering_ID` = o.`Offering_ID`
     WHERE mr.`Registration_ID` IS NULL');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT @unmapped_modules AS legacy_modules_without_offering, @unmapped_registrations AS legacy_registrations_without_new_registration;

-- Drop the legacy foreign keys from postponements (names from the original setup script), when present.
SET @ok = (@unmapped_modules = 0 AND @unmapped_registrations = 0);

SET @sql = IF(@ok AND (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE()
    AND TABLE_NAME = 'postponements' AND CONSTRAINT_NAME = 'postponements_ibfk_2') > 0,
  'ALTER TABLE `postponements` DROP FOREIGN KEY `postponements_ibfk_2`', 'SELECT ''postponements_ibfk_2 not present'' AS info');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(@ok AND (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE()
    AND TABLE_NAME = 'postponements' AND CONSTRAINT_NAME = 'postponements_ibfk_3') > 0,
  'ALTER TABLE `postponements` DROP FOREIGN KEY `postponements_ibfk_3`', 'SELECT ''postponements_ibfk_3 not present'' AS info');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(@ok AND (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE()
    AND TABLE_NAME = 'registration' AND CONSTRAINT_NAME = 'fk_registration_offering') > 0,
  'ALTER TABLE `registration` DROP FOREIGN KEY `fk_registration_offering`', 'SELECT ''fk_registration_offering not present'' AS info');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Drop in dependency order. Guarded so that a failed reconciliation leaves every table in place.
SET @sql = IF(@ok, 'DROP TABLE IF EXISTS `registration`', 'SELECT ''SKIPPED: reconcile first'' AS warning');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = IF(@ok, 'DROP TABLE IF EXISTS `modules`', 'SELECT ''SKIPPED: reconcile first'' AS warning');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = IF(@ok, 'DROP TABLE IF EXISTS `semester`', 'SELECT ''SKIPPED: reconcile first'' AS warning');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = IF(@ok, 'DROP TABLE IF EXISTS `programme`', 'SELECT ''SKIPPED: reconcile first'' AS warning');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = IF(@ok, 'DROP TABLE IF EXISTS `migration_programme_map`', 'SELECT ''SKIPPED: reconcile first'' AS warning');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
