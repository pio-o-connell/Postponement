-- Stage 1 analysis and Stage 5 validation (MySQL). Read-only: run after V20261228 and V20261229.
-- Section A compares record counts (legacy and new should match where the item says "vs"). Every query in
-- section B should return NO rows; any row it returns is a legacy record the migration could not place, or an
-- inconsistency to fix by hand before the Stage 6 switch. B11 normally lists only accounts such as ADMIN.

-- A. Counts
SELECT 'legacy programme codes vs mapped codes' AS item, (SELECT COUNT(*) FROM `programme`) AS legacy,
       (SELECT COUNT(*) FROM `migration_programme_map`) AS new_model
UNION ALL SELECT 'programmes (one per code)', (SELECT COUNT(DISTINCT `Programme_ID`) FROM `migration_programme_map`),
       (SELECT COUNT(*) FROM `academic_programme`)
UNION ALL SELECT 'distinct module codes vs catalogue', (SELECT COUNT(DISTINCT `Module_ID`) FROM `modules`),
       (SELECT COUNT(*) FROM `module_catalogue`)
UNION ALL SELECT 'modules (CRNs) vs offerings', (SELECT COUNT(*) FROM `modules`), (SELECT COUNT(*) FROM `module_offering`)
UNION ALL SELECT 'registrations', (SELECT COUNT(*) FROM `registration`), (SELECT COUNT(*) FROM `module_registration`)
UNION ALL SELECT 'postponements linked', (SELECT COUNT(*) FROM `postponements`), (SELECT COUNT(*) FROM `postponement_academic_link`)
UNION ALL SELECT 'programme applications linked', (SELECT COUNT(*) FROM `programme_application`), (SELECT COUNT(*) FROM `programme_application_link`)
UNION ALL SELECT 'payments (unchanged)', (SELECT COUNT(*) FROM `payments`), (SELECT COUNT(*) FROM `payments`);

-- B1. Legacy programme codes whose _Y<n> suffix disagrees with Prog_Year
SELECT p.`Programme_ID`, p.`Prog_Year` FROM `programme` p
WHERE p.`Programme_ID` REGEXP '_Y[0-9]+$'
  AND SUBSTRING_INDEX(p.`Programme_ID`, '_Y', -1) <> CAST(p.`Prog_Year` AS CHAR);

-- B2. Programmes whose legacy year records disagree on duration or coordinator (coordinator left empty)
SELECT m.`Programme_ID`, COUNT(DISTINCT p.`Num_Years`) AS durations, COUNT(DISTINCT p.`Coord_ID`) AS coordinators
FROM `programme` p JOIN `migration_programme_map` m ON m.`Legacy_Programme_ID` = p.`Programme_ID`
GROUP BY m.`Programme_ID`
HAVING durations > 1 OR coordinators > 1;

-- B3. Module codes used with more than one name (the first alphabetically was kept)
SELECT `Module_ID`, GROUP_CONCAT(DISTINCT `Name` SEPARATOR ' | ') AS names FROM `modules`
GROUP BY `Module_ID` HAVING COUNT(DISTINCT `Name`) > 1;

-- B4. Legacy modules (CRNs) with no offering: their semester has no programme
SELECT m.`Module_ID`, m.`CRN` FROM `modules` m
LEFT JOIN `module_offering` o ON o.`CRN` = m.`CRN` WHERE o.`Offering_ID` IS NULL;

-- B5. Legacy registrations not copied: unknown CRN, or the offering belongs to another programme than the row says
SELECT r.`Student_ID`, r.`CRN`, r.`Programme_ID` FROM `registration` r
LEFT JOIN `module_offering` o ON o.`CRN` = r.`CRN`
LEFT JOIN `programme_year` oy ON oy.`Programme_Year_ID` = o.`Programme_Year_ID`
LEFT JOIN `programme_enrollment` e ON e.`Student_ID` = r.`Student_ID` AND e.`Programme_ID` = oy.`Programme_ID`
LEFT JOIN `module_registration` nr ON nr.`Enrollment_ID` = e.`Enrollment_ID` AND nr.`Offering_ID` = o.`Offering_ID`
WHERE nr.`Registration_ID` IS NULL;

-- B6. Postponements without a link (the student has no matching registration, or it is ambiguous)
SELECT p.`Pos_ID`, p.`Student_ID`, p.`Module_ID`, p.`CRN`, p.`Programme_ID` FROM `postponements` p
LEFT JOIN `postponement_academic_link` l ON l.`Pos_ID` = p.`Pos_ID` WHERE l.`Pos_ID` IS NULL;

-- B7. Postponements whose legacy programme differs from the programme of the linked offering
SELECT p.`Pos_ID`, m.`Programme_ID` AS legacy_programme, oy.`Programme_ID` AS offering_programme
FROM `postponements` p
JOIN `postponement_academic_link` l ON l.`Pos_ID` = p.`Pos_ID`
JOIN `module_registration` r ON r.`Registration_ID` = l.`Registration_ID`
JOIN `module_offering` o ON o.`Offering_ID` = r.`Offering_ID`
JOIN `programme_year` oy ON oy.`Programme_Year_ID` = o.`Programme_Year_ID`
JOIN `migration_programme_map` m ON m.`Legacy_Programme_ID` = p.`Programme_ID`
WHERE m.`Programme_ID` <> oy.`Programme_ID`;

-- B8. Programme applications without a link
SELECT pa.`Group_ID`, pa.`Student_ID`, pa.`Programme_ID` FROM `programme_application` pa
LEFT JOIN `programme_application_link` l ON l.`Group_ID` = pa.`Group_ID` WHERE l.`Group_ID` IS NULL;

-- B9. Offerings whose module is catalogued under a different programme than the programme year
SELECT o.`Offering_ID`, o.`CRN` FROM `module_offering` o
JOIN `programme_module` pm ON pm.`Programme_Module_ID` = o.`Programme_Module_ID`
JOIN `programme_year` py ON py.`Programme_Year_ID` = o.`Programme_Year_ID`
WHERE pm.`Programme_ID` <> py.`Programme_ID`;

-- B10. Payments whose polymorphic application reference matches no postponement or programme application
SELECT pay.`Payment_ID`, pay.`Application_Type`, pay.`Application_ID` FROM `payments` pay
WHERE (pay.`Application_Type` = 'MODULE'
       AND NOT EXISTS (SELECT 1 FROM `postponements` p WHERE p.`Pos_ID` = pay.`Application_ID`))
   OR (pay.`Application_Type` = 'PROGRAMME'
       AND NOT EXISTS (SELECT 1 FROM `programme_application` a WHERE a.`Group_ID` = pay.`Application_ID`));

-- B11. Logins whose USERNAME matches no student or lecturer (accounts such as ADMIN are expected here)
SELECT u.`USER_ID`, u.`USERNAME` FROM `users` u
LEFT JOIN `user_account_identity` i ON i.`USER_ID` = u.`USER_ID` WHERE i.`USER_ID` IS NULL;
