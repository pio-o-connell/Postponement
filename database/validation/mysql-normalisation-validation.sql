-- Post-cutover validation (MySQL), read-only. Run after V20261231 (legacy tables retired).
-- Section A lists record counts. Every query in section B should return NO rows; any row is an
-- inconsistency to fix by hand.

-- A. Counts
SELECT 'programmes' AS item, COUNT(*) AS total FROM `academic_programme`
UNION ALL SELECT 'programme years', COUNT(*) FROM `programme_year`
UNION ALL SELECT 'module catalogue', COUNT(*) FROM `module_catalogue`
UNION ALL SELECT 'module offerings (CRNs)', COUNT(*) FROM `module_offering`
UNION ALL SELECT 'enrolments', COUNT(*) FROM `programme_enrollment`
UNION ALL SELECT 'module registrations', COUNT(*) FROM `module_registration`
UNION ALL SELECT 'postponements', COUNT(*) FROM `postponements`
UNION ALL SELECT 'postponements linked', COUNT(*) FROM `postponement_academic_link`
UNION ALL SELECT 'programme applications', COUNT(*) FROM `programme_application`
UNION ALL SELECT 'programme applications linked', COUNT(*) FROM `programme_application_link`
UNION ALL SELECT 'payments', COUNT(*) FROM `payments`;

-- B0. Legacy tables that should no longer exist (any row means V20261231 has not been applied)
SELECT `TABLE_NAME` FROM information_schema.TABLES
WHERE `TABLE_SCHEMA` = DATABASE()
  AND `TABLE_NAME` IN ('modules', 'programme', 'semester', 'registration', 'migration_programme_map');

-- B1. Postponements whose CRN matches no module offering
SELECT p.`Pos_ID`, p.`Student_ID`, p.`Module_ID`, p.`CRN` FROM `postponements` p
LEFT JOIN `module_offering` o ON o.`CRN` = p.`CRN` WHERE o.`Offering_ID` IS NULL;

-- B2. Postponements without an academic link (the student has no matching registration, or it is ambiguous)
SELECT p.`Pos_ID`, p.`Student_ID`, p.`Module_ID`, p.`CRN`, p.`Programme_ID` FROM `postponements` p
LEFT JOIN `postponement_academic_link` l ON l.`Pos_ID` = p.`Pos_ID` WHERE l.`Pos_ID` IS NULL;

-- B3. Programme applications without a link
SELECT pa.`Group_ID`, pa.`Student_ID`, pa.`Programme_ID` FROM `programme_application` pa
LEFT JOIN `programme_application_link` l ON l.`Group_ID` = pa.`Group_ID` WHERE l.`Group_ID` IS NULL;

-- B4. Offerings whose module is catalogued under a different programme than the programme year
SELECT o.`Offering_ID`, o.`CRN` FROM `module_offering` o
JOIN `programme_module` pm ON pm.`Programme_Module_ID` = o.`Programme_Module_ID`
JOIN `programme_year` py ON py.`Programme_Year_ID` = o.`Programme_Year_ID`
WHERE pm.`Programme_ID` <> py.`Programme_ID`;

-- B5. Registrations whose offering belongs to a different programme than the student's enrolment
SELECT r.`Registration_ID`, e.`Student_ID`, o.`CRN` FROM `module_registration` r
JOIN `programme_enrollment` e ON e.`Enrollment_ID` = r.`Enrollment_ID`
JOIN `module_offering` o ON o.`Offering_ID` = r.`Offering_ID`
JOIN `programme_year` py ON py.`Programme_Year_ID` = o.`Programme_Year_ID`
WHERE py.`Programme_ID` <> e.`Programme_ID`;

-- B6. Payments whose polymorphic application reference matches no postponement or programme application
SELECT pay.`Payment_ID`, pay.`Application_Type`, pay.`Application_ID` FROM `payments` pay
WHERE (pay.`Application_Type` = 'MODULE'
       AND NOT EXISTS (SELECT 1 FROM `postponements` p WHERE p.`Pos_ID` = pay.`Application_ID`))
   OR (pay.`Application_Type` = 'PROGRAMME'
       AND NOT EXISTS (SELECT 1 FROM `programme_application` a WHERE a.`Group_ID` = pay.`Application_ID`));

-- B7. Logins whose USERNAME matches no student or lecturer (accounts such as ADMIN are expected here)
SELECT u.`USER_ID`, u.`USERNAME` FROM `users` u
LEFT JOIN `user_account_identity` i ON i.`USER_ID` = u.`USER_ID` WHERE i.`USER_ID` IS NULL;
