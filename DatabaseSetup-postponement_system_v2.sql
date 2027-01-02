-- Postponement upgrade database: postponement_system_v2
--
-- Creates a NEW, independent MySQL database for the upgraded Postponement application, using the current
-- application schema and the default development seed data. It never touches `spring_project` (the previous
-- database, kept as a fallback) and never drops anything.
--
-- Fresh database setup only. Do not rerun this script or use it to migrate an existing database.
--
-- It does NOT copy student applications or decisions from the previous database.
--
-- Requires an account allowed to create databases (for example root). Afterwards grant the application's database
-- user access to the new database only, e.g.
--   GRANT SELECT, INSERT, UPDATE, DELETE ON `postponement_system_v2`.* TO '<application-user>'@'localhost';
--
-- Development password for all seeded accounts: 123456 (BCrypt hash below). Replace them before any real use.

CREATE DATABASE IF NOT EXISTS `postponement_system_v2`
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `postponement_system_v2`;

-- Academic reference data -------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `lecturer` (
  `Lect_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Lecturer_Email` varchar(30) NOT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Lect_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `student` (
  `Student_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Student_Email` varchar(30) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Student_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Postponement applications, grouping, history -----------------------------------------------------------------------

-- Approved: 'False' = pending, 'True' = approved, 'Rejected', 'Withdrawn'.
-- Lect_ID is the lecturer the application was routed to. It deliberately has no foreign key, so that reassignment
-- and archiving never rewrite an application. Archived_At/Archived_By mark an application archived (never deleted).
CREATE TABLE IF NOT EXISTS `postponements` (
  `Pos_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Student_ID` varchar(10) NOT NULL,
  `Lect_ID` varchar(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  `Module_ID` varchar(10) NOT NULL,
  `Approved` varchar(10) NOT NULL DEFAULT 'False',
  `Version` bigint NOT NULL DEFAULT 0,
  `Decision_Lect_ID` varchar(10) DEFAULT NULL,
  `Rejection_Reason` varchar(1000) DEFAULT NULL,
  `Application_Type` varchar(10) NOT NULL DEFAULT 'MODULE',
  `Group_ID` int(11) DEFAULT NULL,
  `CRN` int(10) DEFAULT NULL,
  `Reason` varchar(1000) DEFAULT NULL,
  `Submitted_At` datetime DEFAULT NULL,
  `Document_Received_At` datetime DEFAULT NULL,
  `Drive_File_ID` varchar(255) DEFAULT NULL,
  `Decision_At` datetime DEFAULT NULL,
  `Withdrawn_At` datetime DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  `Archived_By` varchar(45) DEFAULT NULL,
  PRIMARY KEY (`Pos_ID`,`Student_ID`),
  KEY `Student_ID` (`Student_ID`),
  KEY `Programme_ID` (`Programme_ID`),
  KEY `Module_ID` (`Module_ID`),
  KEY `Lect_ID` (`Lect_ID`),
  KEY `postponements_group` (`Group_ID`),
  CONSTRAINT `postponements_ibfk_4`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=782 DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS `postponement_submission_guard` (
  `Student_ID` varchar(10) NOT NULL,
  `Revision` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`Student_ID`),
  CONSTRAINT `fk_postponement_submission_guard_student`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

DELIMITER //
CREATE TRIGGER `postponement_pending_guard_insert`
BEFORE INSERT ON `postponements`
FOR EACH ROW
BEGIN
  DECLARE conflict_pos INT DEFAULT NULL;
  DECLARE locked_student_id varchar(10) DEFAULT NULL;
  IF UPPER(NEW.`Approved`) = 'FALSE' AND NEW.`Archived_At` IS NULL THEN
    SELECT `Student_ID` INTO locked_student_id
      FROM `student`
      WHERE `Student_ID` = NEW.`Student_ID`
      FOR UPDATE;
    INSERT INTO `postponement_submission_guard` (`Student_ID`, `Revision`)
      VALUES (NEW.`Student_ID`, 1)
      ON DUPLICATE KEY UPDATE `Revision` = NOT `Revision`;
    SELECT p.`Pos_ID` INTO conflict_pos
      FROM `postponements` AS p
      WHERE p.`Student_ID` = NEW.`Student_ID`
        AND UPPER(p.`Approved`) = 'FALSE'
        AND p.`Archived_At` IS NULL
        AND NOT (p.`Group_ID` IS NOT NULL AND NEW.`Group_ID` IS NOT NULL
                 AND p.`Group_ID` = NEW.`Group_ID`)
        AND (p.`Module_ID` = NEW.`Module_ID`
             OR (p.`Programme_ID` = NEW.`Programme_ID`
                 AND (p.`Group_ID` IS NOT NULL OR NEW.`Group_ID` IS NOT NULL
                      OR UPPER(p.`Application_Type`) = 'PROGRAMME'
                      OR UPPER(NEW.`Application_Type`) = 'PROGRAMME')))
      LIMIT 1
      FOR UPDATE;
    IF conflict_pos IS NOT NULL THEN
      SIGNAL SQLSTATE '45000'
        SET MYSQL_ERRNO = 1062,
            MESSAGE_TEXT = 'A conflicting pending postponement already exists';
    END IF;
  END IF;
END//

CREATE TRIGGER `postponement_pending_guard_update`
BEFORE UPDATE ON `postponements`
FOR EACH ROW
BEGIN
  DECLARE conflict_pos INT DEFAULT NULL;
  DECLARE locked_student_id varchar(10) DEFAULT NULL;
  IF NOT (NEW.`Student_ID` <=> OLD.`Student_ID`
      AND NEW.`Module_ID` <=> OLD.`Module_ID`
      AND NEW.`Programme_ID` <=> OLD.`Programme_ID`
      AND NEW.`Approved` <=> OLD.`Approved`
      AND NEW.`Archived_At` <=> OLD.`Archived_At`
      AND NEW.`Group_ID` <=> OLD.`Group_ID`
      AND NEW.`Application_Type` <=> OLD.`Application_Type`)
     AND UPPER(NEW.`Approved`) = 'FALSE'
     AND NEW.`Archived_At` IS NULL THEN
    SELECT `Student_ID` INTO locked_student_id
      FROM `student`
      WHERE `Student_ID` = NEW.`Student_ID`
      FOR UPDATE;
    INSERT INTO `postponement_submission_guard` (`Student_ID`, `Revision`)
      VALUES (NEW.`Student_ID`, 1)
      ON DUPLICATE KEY UPDATE `Revision` = NOT `Revision`;
    SELECT p.`Pos_ID` INTO conflict_pos
      FROM `postponements` AS p
      WHERE p.`Student_ID` = NEW.`Student_ID`
        AND UPPER(p.`Approved`) = 'FALSE'
        AND p.`Archived_At` IS NULL
        AND NOT (p.`Pos_ID` = OLD.`Pos_ID` AND p.`Student_ID` = OLD.`Student_ID`)
        AND NOT (p.`Group_ID` IS NOT NULL AND NEW.`Group_ID` IS NOT NULL
                 AND p.`Group_ID` = NEW.`Group_ID`)
        AND (p.`Module_ID` = NEW.`Module_ID`
             OR (p.`Programme_ID` = NEW.`Programme_ID`
                 AND (p.`Group_ID` IS NOT NULL OR NEW.`Group_ID` IS NOT NULL
                      OR UPPER(p.`Application_Type`) = 'PROGRAMME'
                      OR UPPER(NEW.`Application_Type`) = 'PROGRAMME')))
      LIMIT 1
      FOR UPDATE;
    IF conflict_pos IS NOT NULL THEN
      SIGNAL SQLSTATE '45000'
        SET MYSQL_ERRNO = 1062,
            MESSAGE_TEXT = 'A conflicting pending postponement already exists';
    END IF;
  END IF;
END//
DELIMITER ;


-- One parent record per programme postponement; its module-level records in `postponements` reference it by Group_ID.
-- Coordinator_ID is the programme coordinator with oversight when the application was submitted.
CREATE TABLE IF NOT EXISTS `programme_application` (
  `Group_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Student_ID` varchar(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  `Coordinator_ID` varchar(10) DEFAULT NULL,
  `Reason` varchar(1000) DEFAULT NULL,
  `Submitted_At` datetime NOT NULL,
  `Document_Received_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Group_ID`),
  KEY `programme_application_student` (`Student_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Append-only history of submissions, decisions, reassignments, corrections and archiving.
-- Pos_ID is deliberately not a foreign key so that history survives any later record removal.
CREATE TABLE IF NOT EXISTS `postponement_history` (
  `History_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Pos_ID` int(11) NOT NULL,
  `Event_Type` varchar(30) NOT NULL,
  `Actor` varchar(45) DEFAULT NULL,
  `Previous_Value` varchar(200) DEFAULT NULL,
  `New_Value` varchar(200) DEFAULT NULL,
  `Reason` varchar(1000) DEFAULT NULL,
  `Created_At` datetime NOT NULL,
  PRIMARY KEY (`History_ID`),
  KEY `postponement_history_def` (`Pos_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Spring Security accounts and roles -----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `administrator_change_guard` (
  `guard_id` smallint NOT NULL,
  `revision` boolean NOT NULL DEFAULT false,
  PRIMARY KEY (`guard_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO `administrator_change_guard` (`guard_id`, `revision`) VALUES (1, false);

CREATE TABLE IF NOT EXISTS `users` (
  `USER_ID` int(10) unsigned NOT NULL,
  `USERNAME` varchar(45) NOT NULL,
  `PASSWORD` varchar(100) NOT NULL,
  `ENABLED` tinyint(1) NOT NULL,
  PRIMARY KEY (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `user_roles` (
  `USER_ROLE_ID` int(10) unsigned NOT NULL,
  `USER_ID` int(10) unsigned NOT NULL,
  `AUTHORITY` varchar(45) NOT NULL,
  PRIMARY KEY (`USER_ROLE_ID`),
  KEY `FK_user_roles` (`USER_ID`),
  CONSTRAINT `FK_user_roles` FOREIGN KEY (`USER_ID`) REFERENCES `users` (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `payments` (
  `Payment_ID` bigint unsigned NOT NULL AUTO_INCREMENT,
  `Application_ID` bigint unsigned NOT NULL,
  `Application_Type` varchar(20) NOT NULL,
  `Student_ID` varchar(10) NOT NULL,
  `Amount_Minor` bigint unsigned NOT NULL,
  `Currency` varchar(3) NOT NULL DEFAULT 'EUR',
  `Payment_Status` varchar(30) NOT NULL DEFAULT 'PENDING',
  `Lecturer_Notification_Status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `Stripe_Payment_Intent_ID` varchar(255) DEFAULT NULL,
  `Created_At` datetime NOT NULL,
  `Paid_At` datetime DEFAULT NULL,
  `Updated_At` datetime NOT NULL,
  PRIMARY KEY (`Payment_ID`),
  UNIQUE KEY `uk_payment_application` (`Application_Type`,`Application_ID`),
  UNIQUE KEY `uk_payment_intent` (`Stripe_Payment_Intent_ID`),
  KEY `idx_payment_student` (`Student_ID`),
  KEY `idx_payment_status` (`Payment_Status`),
  CONSTRAINT `chk_payment_amount` CHECK (`Amount_Minor` IN (5000, 10000)),
  CONSTRAINT `chk_payment_currency` CHECK (`Currency` = 'EUR')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `payment_attempts` (
  `Attempt_ID` bigint unsigned NOT NULL AUTO_INCREMENT,
  `Payment_ID` bigint unsigned NOT NULL,
  `Stripe_Session_ID` varchar(255) DEFAULT NULL,
  `Stripe_Payment_Intent_ID` varchar(255) DEFAULT NULL,
  `Attempt_Status` varchar(30) NOT NULL DEFAULT 'PENDING',
  `Idempotency_Key` varchar(255) NOT NULL,
  `Created_At` datetime NOT NULL,
  `Updated_At` datetime NOT NULL,
  PRIMARY KEY (`Attempt_ID`),
  UNIQUE KEY `uk_attempt_session` (`Stripe_Session_ID`),
  UNIQUE KEY `uk_attempt_idempotency` (`Idempotency_Key`),
  KEY `idx_attempt_payment` (`Payment_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `refunds` (
  `Refund_ID` bigint unsigned NOT NULL AUTO_INCREMENT,
  `Payment_ID` bigint unsigned NOT NULL,
  `Stripe_Refund_ID` varchar(255) DEFAULT NULL,
  `Amount_Minor` bigint unsigned NOT NULL,
  `Currency` varchar(3) NOT NULL DEFAULT 'EUR',
  `Refund_Status` varchar(30) NOT NULL DEFAULT 'PENDING',
  `Refund_Reason` varchar(500) DEFAULT NULL,
  `Initiated_By` bigint unsigned NOT NULL,
  `Created_At` datetime NOT NULL,
  `Completed_At` datetime DEFAULT NULL,
  `Updated_At` datetime NOT NULL,
  PRIMARY KEY (`Refund_ID`),
  UNIQUE KEY `uk_refund_stripe` (`Stripe_Refund_ID`),
  KEY `idx_refund_payment` (`Payment_ID`),
  KEY `idx_refund_status` (`Refund_Status`),
  CONSTRAINT `chk_refund_amount` CHECK (`Amount_Minor` > 0),
  CONSTRAINT `chk_refund_currency` CHECK (`Currency` = 'EUR')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `stripe_webhook_events` (
  `Event_ID` bigint unsigned NOT NULL AUTO_INCREMENT,
  `Stripe_Event_ID` varchar(255) NOT NULL,
  `Event_Type` varchar(150) NOT NULL,
  `Processing_Status` varchar(30) NOT NULL DEFAULT 'RECEIVED',
  `Received_At` datetime NOT NULL,
  `Processed_At` datetime DEFAULT NULL,
  `Error_Message` text,
  PRIMARY KEY (`Event_ID`),
  UNIQUE KEY `uk_stripe_event` (`Stripe_Event_ID`),
  KEY `idx_webhook_status` (`Processing_Status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `payment_attempts`
  ADD CONSTRAINT `fk_attempt_payment` FOREIGN KEY (`Payment_ID`) REFERENCES `payments` (`Payment_ID`) ON DELETE CASCADE;
ALTER TABLE `refunds`
  ADD CONSTRAINT `fk_refund_payment` FOREIGN KEY (`Payment_ID`) REFERENCES `payments` (`Payment_ID`) ON DELETE CASCADE;

-- Initial data ---------------------------------------------------------------------------------------------------

INSERT INTO `lecturer`
  (`Lect_ID`, `Firstname`, `Surname`, `Lecturer_Email`) VALUES
  ('L001', 'Mary', 'Griffin', 'MaryGriff@myCIT.ie'),
  ('L002', 'John', 'Murphy', 'JohnM@myCIT.ie'),
  ('L003', 'David', 'Johnson', 'DaveJohnson2@myCIT.ie');

INSERT INTO `student`
  (`Student_ID`, `Firstname`, `Surname`, `Student_Email`) VALUES
  ('R0004444', 'Bill', 'O''Donoghue', 'billodonoghue17@myCIT.ie'),
  ('R0020934', 'Jean', 'Maguire', 'jeanmaguire6@myCIT.ie');

-- Development password for all six accounts: 123456
-- BCrypt ($2a$10$...) hash, verified for this password with Spring Security's BCryptPasswordEncoder.
INSERT INTO `users`
  (`USER_ID`, `USERNAME`, `PASSWORD`, `ENABLED`) VALUES
  (100, 'L001', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (101, 'R0004444', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (102, 'R0020934', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (103, 'L002', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (104, 'L003', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (105, 'ADMIN', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1);

INSERT INTO `user_roles`
  (`USER_ROLE_ID`, `USER_ID`, `AUTHORITY`) VALUES
  (0, 100, 'ROLE_LECTURER'),
  (1, 101, 'ROLE_USER'),
  (2, 102, 'ROLE_USER'),
  (3, 103, 'ROLE_LECTURER'),
  (4, 104, 'ROLE_LECTURER'),
  (5, 105, 'ROLE_ADMIN');

-- ===== Normalised academic model: the authoritative academic schema (migrations V20261228-V20261231) =====
-- Foreign keys use RESTRICT, not CASCADE: academic records are archived (Archived_At), never deleted,
-- so history stays valid.

-- One row per real programme. The coordinator belongs to the programme, not to each year.
CREATE TABLE IF NOT EXISTS `academic_programme` (
  `Programme_ID` varchar(20) NOT NULL,
  `Programme_Name` varchar(100) NOT NULL,
  `Num_Years` int(11) NOT NULL,
  `Coordinator_ID` varchar(10) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Programme_ID`),
  KEY `academic_programme_coordinator` (`Coordinator_ID`),
  CONSTRAINT `ck_academic_programme_years` CHECK (`Num_Years` BETWEEN 1 AND 10),
  CONSTRAINT `fk_academic_programme_coordinator`
    FOREIGN KEY (`Coordinator_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `programme_year` (
  `Programme_Year_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Programme_ID` varchar(20) NOT NULL,
  `Year_Number` int(11) NOT NULL,
  PRIMARY KEY (`Programme_Year_ID`),
  UNIQUE KEY `uk_programme_year` (`Programme_ID`,`Year_Number`),
  UNIQUE KEY `uk_programme_year_programme` (`Programme_Year_ID`,`Programme_ID`),
  CONSTRAINT `ck_programme_year_number` CHECK (`Year_Number` >= 1),
  CONSTRAINT `fk_programme_year_programme`
    FOREIGN KEY (`Programme_ID`) REFERENCES `academic_programme` (`Programme_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Reusable module definition. Module_ID is the module code shown to users (for example COMP8016).
CREATE TABLE IF NOT EXISTS `module_catalogue` (
  `Module_ID` varchar(10) NOT NULL,
  `Module_Name` varchar(100) NOT NULL,
  `Description` varchar(1000) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Module_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `programme_module` (
  `Programme_Module_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Programme_ID` varchar(20) NOT NULL,
  `Module_ID` varchar(10) NOT NULL,
  PRIMARY KEY (`Programme_Module_ID`),
  UNIQUE KEY `uk_programme_module` (`Programme_ID`,`Module_ID`),
  KEY `programme_module_module` (`Module_ID`),
  CONSTRAINT `fk_programme_module_programme`
    FOREIGN KEY (`Programme_ID`) REFERENCES `academic_programme` (`Programme_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_programme_module_module`
    FOREIGN KEY (`Module_ID`) REFERENCES `module_catalogue` (`Module_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- The academic calendar is independent of any programme.
CREATE TABLE IF NOT EXISTS `academic_year` (
  `Academic_Year_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Year_Name` varchar(9) NOT NULL,
  `Start_Date` date NOT NULL,
  `End_Date` date NOT NULL,
  PRIMARY KEY (`Academic_Year_ID`),
  UNIQUE KEY `uk_academic_year_name` (`Year_Name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `academic_semester` (
  `Semester_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Academic_Year_ID` int(11) NOT NULL,
  `Semester_Number` int(11) NOT NULL,
  `Start_Date` date NOT NULL,
  `End_Date` date NOT NULL,
  PRIMARY KEY (`Semester_ID`),
  UNIQUE KEY `uk_academic_semester` (`Academic_Year_ID`,`Semester_Number`),
  CONSTRAINT `fk_academic_semester_year`
    FOREIGN KEY (`Academic_Year_ID`) REFERENCES `academic_year` (`Academic_Year_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- An actual delivery of a module: the CRN, semester and lecturer live here. The service layer must check that
-- the programme module and the programme year belong to the same programme.
CREATE TABLE IF NOT EXISTS `module_offering` (
  `Offering_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Programme_Module_ID` int(11) NOT NULL,
  `Programme_Year_ID` int(11) NOT NULL,
  `Semester_ID` int(11) NOT NULL,
  `CRN` int(10) NOT NULL,
  `Lecturer_ID` varchar(10) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Offering_ID`),
  UNIQUE KEY `uk_module_offering_crn` (`CRN`),
  KEY `module_offering_programme_module` (`Programme_Module_ID`),
  KEY `module_offering_programme_year` (`Programme_Year_ID`),
  KEY `module_offering_semester` (`Semester_ID`),
  KEY `module_offering_lecturer` (`Lecturer_ID`),
  CONSTRAINT `fk_module_offering_programme_module`
    FOREIGN KEY (`Programme_Module_ID`) REFERENCES `programme_module` (`Programme_Module_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_module_offering_programme_year`
    FOREIGN KEY (`Programme_Year_ID`) REFERENCES `programme_year` (`Programme_Year_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_module_offering_semester`
    FOREIGN KEY (`Semester_ID`) REFERENCES `academic_semester` (`Semester_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_module_offering_lecturer`
    FOREIGN KEY (`Lecturer_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Programme_ID is intentionally repeated beside Programme_Year_ID: the composite foreign key guarantees the two
-- agree. The unique active-enrolment key also protects concurrent and direct writes.
CREATE TABLE IF NOT EXISTS `programme_enrollment` (
  `Enrollment_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Student_ID` varchar(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  `Programme_Year_ID` int(11) NOT NULL,
  `Start_Date` date NOT NULL,
  `End_Date` date DEFAULT NULL,
  `Enrollment_Status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `Active_Enrollment` tinyint GENERATED ALWAYS AS (CASE WHEN UPPER(`Enrollment_Status`) = 'ACTIVE' THEN 1 ELSE NULL END) STORED,
  PRIMARY KEY (`Enrollment_ID`),
  UNIQUE KEY `uk_programme_enrollment` (`Student_ID`,`Programme_ID`,`Start_Date`),
  UNIQUE KEY `uk_active_programme_enrollment` (`Student_ID`,`Programme_ID`,`Active_Enrollment`),
  KEY `programme_enrollment_programme_year` (`Programme_Year_ID`,`Programme_ID`),
  CONSTRAINT `fk_programme_enrollment_student`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_programme_enrollment_year`
    FOREIGN KEY (`Programme_Year_ID`,`Programme_ID`) REFERENCES `programme_year` (`Programme_Year_ID`,`Programme_ID`)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `module_registration` (
  `Registration_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Enrollment_ID` int(11) NOT NULL,
  `Offering_ID` int(11) NOT NULL,
  `Registered_At` datetime NOT NULL,
  `Registration_Status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`Registration_ID`),
  UNIQUE KEY `uk_module_registration` (`Enrollment_ID`,`Offering_ID`),
  KEY `module_registration_offering` (`Offering_ID`),
  CONSTRAINT `fk_module_registration_enrollment`
    FOREIGN KEY (`Enrollment_ID`) REFERENCES `programme_enrollment` (`Enrollment_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_module_registration_offering`
    FOREIGN KEY (`Offering_ID`) REFERENCES `module_offering` (`Offering_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Links from the postponement tables to the academic model. Pos_ID has no foreign key
-- because postponements is keyed (Pos_ID, Student_ID); history tables follow the same rule. The legacy
-- Lect_ID, Decision_Lect_ID, Programme_ID, Module_ID and CRN columns are historical snapshots.
CREATE TABLE IF NOT EXISTS `postponement_academic_link` (
  `Pos_ID` int(11) NOT NULL,
  `Registration_ID` int(11) NOT NULL,
  PRIMARY KEY (`Pos_ID`),
  KEY `postponement_academic_link_registration` (`Registration_ID`),
  CONSTRAINT `fk_postponement_link_registration`
    FOREIGN KEY (`Registration_ID`) REFERENCES `module_registration` (`Registration_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `programme_application_link` (
  `Group_ID` int(11) NOT NULL,
  `Enrollment_ID` int(11) NOT NULL,
  PRIMARY KEY (`Group_ID`),
  KEY `programme_application_link_enrollment` (`Enrollment_ID`),
  CONSTRAINT `fk_programme_application_link_group`
    FOREIGN KEY (`Group_ID`) REFERENCES `programme_application` (`Group_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_programme_application_link_enrollment`
    FOREIGN KEY (`Enrollment_ID`) REFERENCES `programme_enrollment` (`Enrollment_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Explicit link from a login to the student and/or lecturer identity, replacing the convention USERNAME = ID.
-- A person who is both a student and a lecturer keeps one login. Credentials stay in `users`.
CREATE TABLE IF NOT EXISTS `user_account_identity` (
  `USER_ID` int(10) unsigned NOT NULL,
  `Student_ID` varchar(10) DEFAULT NULL,
  `Lect_ID` varchar(10) DEFAULT NULL,
  PRIMARY KEY (`USER_ID`),
  UNIQUE KEY `uk_identity_student` (`Student_ID`),
  UNIQUE KEY `uk_identity_lecturer` (`Lect_ID`),
  CONSTRAINT `ck_identity_present` CHECK (`Student_ID` IS NOT NULL OR `Lect_ID` IS NOT NULL),
  CONSTRAINT `fk_identity_user`
    FOREIGN KEY (`USER_ID`) REFERENCES `users` (`USER_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_identity_student`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_identity_lecturer`
    FOREIGN KEY (`Lect_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Development academic data: MTU seed

INSERT INTO academic_programme (Programme_ID, Programme_Name, Num_Years, Coordinator_ID) VALUES
    ('CR_KCCMP_8', 'Certificate in Cloud Computing', 1, 'L001'),
    ('CR_KCLCO_8', 'Higher Diploma in Cloud Computing', 2, 'L002'),
    ('CR_KCLDC_9', 'MSc in Cloud Computing', 2, 'L003'),
    ('CR_SDAAT_9', 'Postgraduate Certificate in Data Science and Analytics', 1, 'L001'),
    ('CR_SDAAN_8', 'Higher Diploma in Science in Data Science and Analytics', 2, 'L002'),
    ('CR_SDAAN_9', 'MSc in Data Science and Analytics', 1, 'L003');

INSERT INTO programme_year (Programme_Year_ID, Programme_ID, Year_Number) VALUES
    (1, 'CR_KCCMP_8', 1),
    (2, 'CR_KCLCO_8', 1),
    (3, 'CR_KCLCO_8', 2),
    (4, 'CR_KCLDC_9', 1),
    (5, 'CR_KCLDC_9', 2),
    (6, 'CR_SDAAT_9', 1),
    (7, 'CR_SDAAN_8', 1),
    (8, 'CR_SDAAN_8', 2),
    (9, 'CR_SDAAN_9', 1);

INSERT INTO module_catalogue (Module_ID, Module_Name) VALUES
    ('COMP8062', 'Cloud Automation and Orchestration'),
    ('COMP8059', 'Cloud Infrastructure'),
    ('SOFT8021', 'Cloud Architectures'),
    ('COMP7044', 'Systems Scripting'),
    ('CYBR9023', 'Cloud Security Architecting'),
    ('SOFT7004', 'Object Oriented Principles'),
    ('SOFT7006', 'Operating Systems'),
    ('SOFT7007', 'Requirements Engineering'),
    ('DATA8002', 'Data Management Systems'),
    ('COMP6029', 'Network Systems'),
    ('COMP8038', 'Cloud Computing with Python'),
    ('COMP8058', 'Computer Science Project'),
    ('COMP9075', 'Cloud Strategy and Optimisation'),
    ('COMP9076', 'Virtual Environments'),
    ('COMP9078', 'Next Generation Networks'),
    ('COMP9011', 'Research Practice and Ethics'),
    ('COMP9071', 'Fraud and Anomaly Detection'),
    ('COMH9004', 'Cloud Storage Infrastructures'),
    ('COMP9077', 'Network Management'),
    ('SOFT8025', 'Scalable Microservices'),
    ('COMP9072', 'Distributed Ledger Technology'),
    ('COMP9028', 'Research Project'),
    ('DATA9009', 'Data Science Principles'),
    ('STAT8010', 'Introduction to R for Data Science'),
    ('STAT9012', 'Statistics and Probability'),
    ('STAT9005', 'Time Series Analysis'),
    ('STAT9004', 'Regression Analysis'),
    ('STAT9013', 'Data Mining and Statistical Modelling'),
    ('COMP8060', 'Scientific Programming in Python'),
    ('STAT8006', 'Applied Statistics and Probability'),
    ('DATA8001', 'Data Science and Analytics'),
    ('MATH8009', 'Mathematical Methods and Modelling'),
    ('STAT8011', 'Regression Analysis'),
    ('DATA8008', 'Data Visualisation and Analytics'),
    ('STAT8008', 'Time Series and PCA'),
    ('COMP8043', 'Machine Learning'),
    ('DATA8005', 'Distributed Data Management'),
    ('DATA8006', 'Data Science Analytics Project'),
    ('DATA9008', 'Practical Data Management Systems'),
    ('DATA9005', 'Data Analytics and Visualisation'),
    ('COMP9060', 'Applied Machine Learning'),
    ('STAT9014', 'Multivariate Modelling'),
    ('MATH9001', 'Research Methods'),
    ('DATA9003', 'Research Project – Data Science');

INSERT INTO programme_module (Programme_Module_ID, Programme_ID, Module_ID) VALUES
    (1, 'CR_KCCMP_8', 'COMP8062'),
    (2, 'CR_KCCMP_8', 'COMP8059'),
    (3, 'CR_KCCMP_8', 'SOFT8021'),
    (4, 'CR_KCCMP_8', 'COMP7044'),
    (5, 'CR_KCCMP_8', 'CYBR9023'),
    (6, 'CR_KCLCO_8', 'SOFT7004'),
    (7, 'CR_KCLCO_8', 'SOFT7006'),
    (8, 'CR_KCLCO_8', 'SOFT7007'),
    (9, 'CR_KCLCO_8', 'DATA8002'),
    (10, 'CR_KCLCO_8', 'COMP6029'),
    (11, 'CR_KCLCO_8', 'COMP7044'),
    (12, 'CR_KCLCO_8', 'COMP8038'),
    (13, 'CR_KCLCO_8', 'COMP8059'),
    (14, 'CR_KCLCO_8', 'SOFT8021'),
    (15, 'CR_KCLCO_8', 'COMP8058'),
    (16, 'CR_KCLDC_9', 'COMP9075'),
    (17, 'CR_KCLDC_9', 'COMP9076'),
    (18, 'CR_KCLDC_9', 'COMP8062'),
    (19, 'CR_KCLDC_9', 'COMP9078'),
    (20, 'CR_KCLDC_9', 'COMP9011'),
    (21, 'CR_KCLDC_9', 'COMP9071'),
    (22, 'CR_KCLDC_9', 'COMH9004'),
    (23, 'CR_KCLDC_9', 'COMP9077'),
    (24, 'CR_KCLDC_9', 'SOFT8025'),
    (25, 'CR_KCLDC_9', 'COMP9072'),
    (26, 'CR_KCLDC_9', 'COMP9028'),
    (27, 'CR_SDAAT_9', 'DATA9009'),
    (28, 'CR_SDAAT_9', 'STAT8010'),
    (29, 'CR_SDAAT_9', 'STAT9012'),
    (30, 'CR_SDAAT_9', 'STAT9005'),
    (31, 'CR_SDAAT_9', 'STAT9004'),
    (32, 'CR_SDAAT_9', 'STAT9013'),
    (33, 'CR_SDAAN_8', 'COMP8060'),
    (34, 'CR_SDAAN_8', 'STAT8006'),
    (35, 'CR_SDAAN_8', 'STAT8010'),
    (36, 'CR_SDAAN_8', 'DATA8001'),
    (37, 'CR_SDAAN_8', 'DATA8002'),
    (38, 'CR_SDAAN_8', 'MATH8009'),
    (39, 'CR_SDAAN_8', 'STAT8011'),
    (40, 'CR_SDAAN_8', 'DATA8008'),
    (41, 'CR_SDAAN_8', 'STAT8008'),
    (42, 'CR_SDAAN_8', 'COMP8043'),
    (43, 'CR_SDAAN_8', 'DATA8005'),
    (44, 'CR_SDAAN_8', 'DATA8006'),
    (45, 'CR_SDAAN_9', 'DATA9009'),
    (46, 'CR_SDAAN_9', 'STAT8010'),
    (47, 'CR_SDAAN_9', 'COMP8060'),
    (48, 'CR_SDAAN_9', 'DATA9008'),
    (49, 'CR_SDAAN_9', 'STAT9012'),
    (50, 'CR_SDAAN_9', 'STAT9005'),
    (51, 'CR_SDAAN_9', 'STAT9004'),
    (52, 'CR_SDAAN_9', 'DATA9005'),
    (53, 'CR_SDAAN_9', 'COMP9060'),
    (54, 'CR_SDAAN_9', 'STAT9014'),
    (55, 'CR_SDAAN_9', 'STAT9013'),
    (56, 'CR_SDAAN_9', 'MATH9001'),
    (57, 'CR_SDAAN_9', 'DATA9003');

-- Synthetic academic calendar for development only.
INSERT INTO academic_year (Academic_Year_ID, Year_Name, Start_Date, End_Date) VALUES
    (1, '2026/27', '2026-09-01', '2027-08-31'),
    (2, '2027/28', '2027-09-01', '2028-08-31');
INSERT INTO academic_semester (Semester_ID, Academic_Year_ID, Semester_Number, Start_Date, End_Date) VALUES
    (1, 1, 1, '2026-09-01', '2026-12-20'),
    (2, 1, 2, '2027-01-10', '2027-05-20'),
    (3, 1, 3, '2027-05-24', '2027-08-31'),
    (4, 2, 1, '2027-09-01', '2027-12-20'),
    (5, 2, 2, '2028-01-10', '2028-05-20'),
    (6, 2, 3, '2028-05-24', '2028-08-31');


-- Synthetic CRNs 900001+ and lecturer assignments are test data.
INSERT INTO module_offering (Offering_ID, Programme_Module_ID, Programme_Year_ID, Semester_ID, CRN, Lecturer_ID) VALUES
    (1, 1, 1, 1, 900001, 'L001'),
    (2, 2, 1, 1, 900002, 'L001'),
    (3, 3, 1, 2, 900003, 'L001'),
    (4, 4, 1, 2, 900004, 'L001'),
    (5, 5, 1, 2, 900005, 'L001'),
    (6, 6, 2, 1, 900006, 'L002'),
    (7, 7, 2, 1, 900007, 'L002'),
    (8, 8, 2, 1, 900008, 'L002'),
    (9, 9, 2, 2, 900009, 'L002'),
    (10, 10, 2, 2, 900010, 'L002'),
    (11, 11, 2, 2, 900011, 'L002'),
    (12, 12, 3, 4, 900012, 'L002'),
    (13, 13, 3, 4, 900013, 'L002'),
    (14, 14, 3, 5, 900014, 'L002'),
    (15, 15, 3, 5, 900015, 'L002'),
    (16, 16, 4, 1, 900016, 'L003'),
    (17, 17, 4, 1, 900017, 'L003'),
    (18, 18, 4, 1, 900018, 'L003'),
    (19, 19, 4, 2, 900019, 'L003'),
    (20, 20, 4, 2, 900020, 'L003'),
    (21, 21, 4, 2, 900021, 'L003'),
    (22, 22, 5, 4, 900022, 'L003'),
    (23, 23, 5, 4, 900023, 'L003'),
    (24, 24, 5, 4, 900024, 'L003'),
    (25, 25, 5, 4, 900025, 'L003'),
    (26, 26, 5, 5, 900026, 'L003'),
    (27, 27, 6, 1, 900027, 'L001'),
    (28, 28, 6, 1, 900028, 'L001'),
    (29, 29, 6, 1, 900029, 'L001'),
    (30, 30, 6, 2, 900030, 'L001'),
    (31, 31, 6, 2, 900031, 'L001'),
    (32, 32, 6, 2, 900032, 'L001'),
    (33, 33, 7, 1, 900033, 'L002'),
    (34, 34, 7, 1, 900034, 'L002'),
    (35, 35, 7, 1, 900035, 'L002'),
    (36, 36, 7, 2, 900036, 'L002'),
    (37, 37, 7, 2, 900037, 'L002'),
    (38, 38, 7, 2, 900038, 'L002'),
    (39, 39, 8, 4, 900039, 'L002'),
    (40, 40, 8, 4, 900040, 'L002'),
    (41, 41, 8, 4, 900041, 'L002'),
    (42, 42, 8, 4, 900042, 'L002'),
    (43, 43, 8, 5, 900043, 'L002'),
    (44, 44, 8, 5, 900044, 'L002'),
    (45, 45, 9, 1, 900045, 'L003'),
    (46, 46, 9, 1, 900046, 'L003'),
    (47, 47, 9, 1, 900047, 'L003'),
    (48, 48, 9, 1, 900048, 'L003'),
    (49, 49, 9, 1, 900049, 'L003'),
    (50, 50, 9, 1, 900050, 'L003'),
    (51, 51, 9, 2, 900051, 'L003'),
    (52, 52, 9, 2, 900052, 'L003'),
    (53, 53, 9, 2, 900053, 'L003'),
    (54, 54, 9, 2, 900054, 'L003'),
    (55, 55, 9, 2, 900055, 'L003'),
    (56, 56, 9, 2, 900056, 'L003'),
    (57, 57, 9, 3, 900057, 'L003');

INSERT INTO programme_enrollment (Enrollment_ID, Student_ID, Programme_ID, Programme_Year_ID, Start_Date, Enrollment_Status) VALUES
    (1, 'R0004444', 'CR_SDAAT_9', 6, '2026-09-01', 'ACTIVE'),
    (2, 'R0020934', 'CR_KCCMP_8', 1, '2026-09-01', 'ACTIVE');
INSERT INTO module_registration (Registration_ID, Enrollment_ID, Offering_ID, Registered_At, Registration_Status) VALUES
    (1, 1, 27, '2026-09-01 09:00:00', 'ACTIVE'),
    (2, 2, 1, '2026-09-01 09:00:00', 'ACTIVE');
INSERT INTO user_account_identity (USER_ID, Student_ID, Lect_ID) VALUES
    (100, NULL, 'L001'),
    (101, 'R0004444', NULL),
    (102, 'R0020934', NULL),
    (103, NULL, 'L002'),
    (104, NULL, 'L003');

-- A recorded postponement CRN must be a real module offering.
ALTER TABLE `postponements`
  ADD CONSTRAINT `fk_postponements_offering` FOREIGN KEY (`CRN`) REFERENCES `module_offering` (`CRN`)
  ON DELETE RESTRICT ON UPDATE CASCADE;