-- Data from postponement_system_v2-before-neon.sql.
-- Intended for an empty database initialized with DatabaseSetup-postgresql.sql.
-- Contains personal data and password hashes; handle as sensitive.

BEGIN;

INSERT INTO lecturer (lect_id, firstname, surname, lecturer_email, archived_at) VALUES
    ('L001', 'Mary', 'Griffin', 'MaryGriff@myCIT.ie', NULL),
    ('L002', 'John', 'Murphy', 'JohnM@myCIT.ie', NULL),
    ('L003', 'David', 'Johnson', 'DaveJohnson2@myCIT.ie', NULL);

INSERT INTO student (student_id, firstname, surname, student_email, archived_at) VALUES
    ('R0004444', 'Bill', 'O''Donoghue', 'billodonoghue17@myCIT.ie', NULL),
    ('R0020934', 'Jean', 'Maguire', 'jeanmaguire6@myCIT.ie', NULL);

INSERT INTO programme (programme_id, num_years, coord_id, prog_year, archived_at) VALUES
    ('KCLDC_Y4', 4, 'L002', 4, NULL),
    ('KCMSD_Y5', 5, 'L001', 5, NULL);

INSERT INTO semester (semester_id, programme_id, startdate, finishdate) VALUES
    ('KCLDC_Y4_S1', 'KCLDC_Y4', 'Sept', 'Dec'),
    ('KCLDC_Y4_S2', 'KCLDC_Y4', 'Jan', 'May'),
    ('KCMSD_Y5_S1', 'KCMSD_Y5', 'Jan', 'May'),
    ('KCMSD_Y5_S2', 'KCMSD_Y5', 'Sept', 'Dec');

INSERT INTO modules (module_id, crn, name, lect_id, semester_id, archived_at) VALUES
    ('COMP8016', 22780, 'Business Intelligence', 'L002', 'KCLDC_Y4_S1', NULL),
    ('COMP8016', 24249, 'Business Intelligence', 'L002', 'KCMSD_Y5_S2', NULL),
    ('COMP8038', 23317, 'Cloud Computing with Python', 'L001', 'KCLDC_Y4_S1', NULL),
    ('COMP8040', 24248, 'Cloud Application Frameworks', 'L001', 'KCMSD_Y5_S2', NULL);

INSERT INTO registration (student_id, crn, programme_id) VALUES
    ('R0020934', 22780, 'KCLDC_Y4'),
    ('R0020934', 23317, 'KCLDC_Y4'),
    ('R0004444', 24248, 'KCMSD_Y5');

INSERT INTO postponements (
    pos_id, student_id, lect_id, programme_id, module_id, approved, version,
    decision_lect_id, rejection_reason, application_type, group_id, crn, reason,
    submitted_at, document_received_at, decision_at, withdrawn_at, archived_at, archived_by
) VALUES
    (1, 'R0004444', 'L001', 'KCMSD_Y5', 'COMP8040', 'False', 0,
     NULL, NULL, 'MODULE', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL);

INSERT INTO users (user_id, username, password, enabled) VALUES
    (100, 'L001', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', TRUE),
    (101, 'R0004444', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', TRUE),
    (102, 'R0020934', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', TRUE),
    (103, 'L002', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', TRUE),
    (104, 'L003', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', TRUE),
    (105, 'ADMIN', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', TRUE);

INSERT INTO user_roles (user_role_id, user_id, authority) VALUES
    (0, 100, 'ROLE_LECTURER'),
    (1, 101, 'ROLE_USER'),
    (2, 102, 'ROLE_USER'),
    (3, 103, 'ROLE_LECTURER'),
    (4, 104, 'ROLE_LECTURER'),
    (5, 105, 'ROLE_ADMIN');

-- Expected counts: 3, 2, 2, 4, 4, 3, 1, 6, 6 respectively.
SELECT COUNT(*) AS lecturer_count FROM lecturer;
SELECT COUNT(*) AS student_count FROM student;
SELECT COUNT(*) AS programme_count FROM programme;
SELECT COUNT(*) AS semester_count FROM semester;
SELECT COUNT(*) AS modules_count FROM modules;
SELECT COUNT(*) AS registration_count FROM registration;
SELECT COUNT(*) AS postponements_count FROM postponements;
SELECT COUNT(*) AS users_count FROM users;
SELECT COUNT(*) AS user_roles_count FROM user_roles;

COMMIT;
