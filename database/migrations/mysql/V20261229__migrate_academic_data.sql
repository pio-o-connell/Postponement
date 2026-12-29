-- Normalised academic model, stages 3-4 (MySQL): copy legacy data into the new tables.
-- Back up first, and apply V20261228__create_normalised_academic_schema.sql before this file.
-- Read-only with respect to the legacy tables. Re-runnable: it only adds missing rows and never overwrites rows
-- an administrator has since edited, so it can be repeated to catch up just before the Stage 6 switch.
-- Check the outcome with database/validation/mysql-normalisation-validation.sql.
--
-- Assumptions (all reviewable afterwards in the admin screens):
--  * The legacy data carries no academic-year dates, so everything is placed in academic year 2026/27.
--  * Legacy semesters only record a start month. Sept-Dec becomes Semester 1 and Jan-May Semester 2; the S1/S2
--    suffix of a legacy Semester_ID is NOT used, because KCMSD_Y5_S1 starts in January.
--  * Legacy programme codes carry the year as a _Y<n> suffix (KCLDC_Y4). That suffix is read here, once, to find
--    the real programme code (KCLDC); the year number itself comes from the Prog_Year column.
--  * Programme_Name starts as the programme code because no name exists to copy; edit it after migration.
--  * A student's enrolment year is the highest year among their legacy registrations for that programme.
--  * Registered_At and enrolment Start_Date are unknown for legacy rows: the migration time and the academic-year
--    start are used respectively.

INSERT INTO `academic_year` (`Year_Name`, `Start_Date`, `End_Date`)
VALUES ('2026/27', '2026-09-01', '2027-08-31')
ON DUPLICATE KEY UPDATE `Year_Name` = `Year_Name`;

INSERT INTO `academic_semester` (`Academic_Year_ID`, `Semester_Number`, `Start_Date`, `End_Date`)
SELECT ay.`Academic_Year_ID`, s.`Semester_Number`, s.`Start_Date`, s.`End_Date`
FROM `academic_year` ay
JOIN (SELECT 1 AS `Semester_Number`, DATE '2026-09-01' AS `Start_Date`, DATE '2026-12-31' AS `End_Date`
      UNION ALL
      SELECT 2, DATE '2027-01-01', DATE '2027-05-31') s
WHERE ay.`Year_Name` = '2026/27'
ON DUPLICATE KEY UPDATE `Semester_Number` = `academic_semester`.`Semester_Number`;

INSERT INTO `migration_programme_map` (`Legacy_Programme_ID`, `Programme_ID`, `Year_Number`)
SELECT p.`Programme_ID`,
       CASE WHEN p.`Programme_ID` REGEXP '_Y[0-9]+$'
            THEN LEFT(p.`Programme_ID`,
                      CHAR_LENGTH(p.`Programme_ID`) - CHAR_LENGTH(SUBSTRING_INDEX(p.`Programme_ID`, '_Y', -1)) - 2)
            ELSE p.`Programme_ID` END,
       p.`Prog_Year`
FROM `programme` p
ON DUPLICATE KEY UPDATE `Legacy_Programme_ID` = `migration_programme_map`.`Legacy_Programme_ID`;

-- One programme per code. If its legacy year records disagree about the coordinator, none is chosen (see validation).
INSERT INTO `academic_programme` (`Programme_ID`, `Programme_Name`, `Num_Years`, `Coordinator_ID`, `Archived_At`)
SELECT m.`Programme_ID`, m.`Programme_ID`,
       GREATEST(MAX(p.`Num_Years`), MAX(p.`Prog_Year`)),
       CASE WHEN COUNT(DISTINCT p.`Coord_ID`) = 1 THEN MAX(p.`Coord_ID`) END,
       CASE WHEN COUNT(p.`Archived_At`) = COUNT(*) THEN MAX(p.`Archived_At`) END
FROM `programme` p
JOIN `migration_programme_map` m ON m.`Legacy_Programme_ID` = p.`Programme_ID`
GROUP BY m.`Programme_ID`
ON DUPLICATE KEY UPDATE `Programme_ID` = `academic_programme`.`Programme_ID`;

-- Year 1..Num_Years are generated for every programme.
INSERT INTO `programme_year` (`Programme_ID`, `Year_Number`)
SELECT ap.`Programme_ID`, n.`n`
FROM `academic_programme` ap
JOIN (SELECT 1 AS `n` UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
      UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10) n
  ON n.`n` <= ap.`Num_Years`
ON DUPLICATE KEY UPDATE `Programme_ID` = `programme_year`.`Programme_ID`;

-- One definition per module code. If the legacy rows disagree on the name, the alphabetically first is used.
INSERT INTO `module_catalogue` (`Module_ID`, `Module_Name`, `Archived_At`)
SELECT m.`Module_ID`, MIN(m.`Name`),
       CASE WHEN COUNT(m.`Archived_At`) = COUNT(*) THEN MAX(m.`Archived_At`) END
FROM `modules` m
GROUP BY m.`Module_ID`
ON DUPLICATE KEY UPDATE `Module_ID` = `module_catalogue`.`Module_ID`;

INSERT INTO `programme_module` (`Programme_ID`, `Module_ID`)
SELECT DISTINCT map.`Programme_ID`, m.`Module_ID`
FROM `modules` m
JOIN `semester` s ON s.`Semester_ID` = m.`Semester_ID`
JOIN `migration_programme_map` map ON map.`Legacy_Programme_ID` = s.`Programme_ID`
ON DUPLICATE KEY UPDATE `Programme_ID` = `programme_module`.`Programme_ID`;

-- Existing CRNs and lecturer assignments are kept exactly.
INSERT INTO `module_offering`
  (`Programme_Module_ID`, `Programme_Year_ID`, `Semester_ID`, `CRN`, `Lecturer_ID`, `Archived_At`)
SELECT pm.`Programme_Module_ID`, py.`Programme_Year_ID`, sem.`Semester_ID`, m.`CRN`, m.`Lect_ID`, m.`Archived_At`
FROM `modules` m
JOIN `semester` s ON s.`Semester_ID` = m.`Semester_ID`
JOIN `migration_programme_map` map ON map.`Legacy_Programme_ID` = s.`Programme_ID`
JOIN `programme_module` pm ON pm.`Programme_ID` = map.`Programme_ID` AND pm.`Module_ID` = m.`Module_ID`
JOIN `programme_year` py ON py.`Programme_ID` = map.`Programme_ID` AND py.`Year_Number` = map.`Year_Number`
JOIN `academic_year` ay ON ay.`Year_Name` = '2026/27'
JOIN `academic_semester` sem ON sem.`Academic_Year_ID` = ay.`Academic_Year_ID`
 AND sem.`Semester_Number` = CASE s.`StartDate` WHEN 'Sept' THEN 1 ELSE 2 END
ON DUPLICATE KEY UPDATE `Offering_ID` = `module_offering`.`Offering_ID`;

INSERT INTO `programme_enrollment`
  (`Student_ID`, `Programme_ID`, `Programme_Year_ID`, `Start_Date`, `Enrollment_Status`)
SELECT r.`Student_ID`, r.`Programme_ID`, py.`Programme_Year_ID`, ay.`Start_Date`, 'ACTIVE'
FROM (SELECT g.`Student_ID`, map.`Programme_ID`, MAX(map.`Year_Number`) AS `Year_Number`
      FROM `registration` g
      JOIN `migration_programme_map` map ON map.`Legacy_Programme_ID` = g.`Programme_ID`
      GROUP BY g.`Student_ID`, map.`Programme_ID`) r
JOIN `programme_year` py ON py.`Programme_ID` = r.`Programme_ID` AND py.`Year_Number` = r.`Year_Number`
JOIN `academic_year` ay ON ay.`Year_Name` = '2026/27'
WHERE NOT EXISTS (SELECT 1 FROM `programme_enrollment` e
                  WHERE e.`Student_ID` = r.`Student_ID` AND e.`Programme_ID` = r.`Programme_ID`);

-- Legacy registrations whose offering belongs to a different programme than the registration row are not copied;
-- the validation script lists them.
INSERT INTO `module_registration` (`Enrollment_ID`, `Offering_ID`, `Registered_At`, `Registration_Status`)
SELECT e.`Enrollment_ID`, o.`Offering_ID`, NOW(), 'ACTIVE'
FROM `registration` r
JOIN `migration_programme_map` rm ON rm.`Legacy_Programme_ID` = r.`Programme_ID`
JOIN `programme_enrollment` e ON e.`Student_ID` = r.`Student_ID` AND e.`Programme_ID` = rm.`Programme_ID`
 AND e.`Enrollment_ID` = (SELECT MAX(e2.`Enrollment_ID`) FROM `programme_enrollment` e2
                          WHERE e2.`Student_ID` = e.`Student_ID` AND e2.`Programme_ID` = e.`Programme_ID`)
JOIN `module_offering` o ON o.`CRN` = r.`CRN`
JOIN `programme_year` oy ON oy.`Programme_Year_ID` = o.`Programme_Year_ID` AND oy.`Programme_ID` = e.`Programme_ID`
ON DUPLICATE KEY UPDATE `Registration_ID` = `module_registration`.`Registration_ID`;

-- A postponement is linked when exactly one of the student's registrations matches its module (and CRN if recorded).
INSERT INTO `postponement_academic_link` (`Pos_ID`, `Registration_ID`)
SELECT p.`Pos_ID`, MIN(r.`Registration_ID`)
FROM `postponements` p
JOIN `programme_enrollment` e ON e.`Student_ID` = p.`Student_ID`
JOIN `module_registration` r ON r.`Enrollment_ID` = e.`Enrollment_ID`
JOIN `module_offering` o ON o.`Offering_ID` = r.`Offering_ID`
JOIN `programme_module` pm ON pm.`Programme_Module_ID` = o.`Programme_Module_ID` AND pm.`Module_ID` = p.`Module_ID`
WHERE p.`CRN` IS NULL OR p.`CRN` = o.`CRN`
GROUP BY p.`Pos_ID`
HAVING COUNT(*) = 1
ON DUPLICATE KEY UPDATE `Pos_ID` = `postponement_academic_link`.`Pos_ID`;

INSERT INTO `programme_application_link` (`Group_ID`, `Enrollment_ID`)
SELECT pa.`Group_ID`, MAX(e.`Enrollment_ID`)
FROM `programme_application` pa
JOIN `migration_programme_map` pm ON pm.`Legacy_Programme_ID` = pa.`Programme_ID`
JOIN `programme_enrollment` e ON e.`Student_ID` = pa.`Student_ID` AND e.`Programme_ID` = pm.`Programme_ID`
GROUP BY pa.`Group_ID`
ON DUPLICATE KEY UPDATE `Group_ID` = `programme_application_link`.`Group_ID`;

-- One-off read of the legacy convention USERNAME = Student_ID / Lect_ID, recorded as an explicit link.
INSERT INTO `user_account_identity` (`USER_ID`, `Student_ID`, `Lect_ID`)
SELECT u.`USER_ID`, s.`Student_ID`, l.`Lect_ID`
FROM `users` u
LEFT JOIN `student` s ON s.`Student_ID` = u.`USERNAME`
LEFT JOIN `lecturer` l ON l.`Lect_ID` = u.`USERNAME`
WHERE s.`Student_ID` IS NOT NULL OR l.`Lect_ID` IS NOT NULL
ON DUPLICATE KEY UPDATE `USER_ID` = `user_account_identity`.`USER_ID`;
