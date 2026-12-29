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
  CHARACTER SET utf8;

USE `postponement_system_v2`;

-- Academic reference data -------------------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `lecturer` (
  `Lect_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Lecturer_Email` varchar(30) NOT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Lect_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `student` (
  `Student_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Student_Email` varchar(30) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Student_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- Coord_ID is the programme coordinator; it is nullable so that an assignment can be removed.
CREATE TABLE IF NOT EXISTS `programme` (
  `Programme_ID` varchar(20) NOT NULL,
  `Num_Years` int(11) NOT NULL,
  `Coord_ID` varchar(10) DEFAULT NULL,
  `Prog_Year` int(11) NOT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Programme_ID`),
  KEY `Coord_ID` (`Coord_ID`),
  CONSTRAINT `programme_ibfk_1`
    FOREIGN KEY (`Coord_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `semester` (
  `Semester_ID` varchar(20) NOT NULL,
  `Programme_ID` varchar(20) DEFAULT NULL,
  `StartDate` enum('Sept','Jan') NOT NULL,
  `FinishDate` enum('Dec','May') NOT NULL,
  PRIMARY KEY (`Semester_ID`),
  KEY `Programme_ID` (`Programme_ID`),
  CONSTRAINT `semester_ibfk_2`
    FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- Lect_ID is the lecturer assigned to the module; it is nullable so that an assignment can be removed.
CREATE TABLE IF NOT EXISTS `modules` (
  `Module_ID` varchar(10) NOT NULL,
  `CRN` int(10) NOT NULL,
  `Name` varchar(45) NOT NULL,
  `Lect_ID` varchar(20) DEFAULT NULL,
  `Semester_ID` varchar(20) NOT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Module_ID`,`CRN`),
  UNIQUE KEY `CRN` (`CRN`),
  KEY `Lect_ID` (`Lect_ID`),
  KEY `Semester_ID` (`Semester_ID`),
  CONSTRAINT `modules_ibfk_1`
    FOREIGN KEY (`Lect_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT `modules_ibfk_2`
    FOREIGN KEY (`Semester_ID`) REFERENCES `semester` (`Semester_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `registration` (
  `Student_ID` varchar(10) NOT NULL,
  `CRN` int(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  PRIMARY KEY (`Student_ID`,`CRN`),
  KEY `CRN` (`CRN`),
  KEY `Programme_ID` (`Programme_ID`),
  CONSTRAINT `registration_ibfk_1`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `registration_ibfk_2`
    FOREIGN KEY (`CRN`) REFERENCES `modules` (`CRN`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `registration_ibfk_3`
    FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
  CONSTRAINT `postponements_ibfk_2`
    FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `postponements_ibfk_3`
    FOREIGN KEY (`Module_ID`) REFERENCES `modules` (`Module_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `postponements_ibfk_4`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=782 DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- Spring Security accounts and roles -----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `users` (
  `USER_ID` int(10) unsigned NOT NULL,
  `USERNAME` varchar(45) NOT NULL,
  `PASSWORD` varchar(100) NOT NULL,
  `ENABLED` tinyint(1) NOT NULL,
  PRIMARY KEY (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `user_roles` (
  `USER_ROLE_ID` int(10) unsigned NOT NULL,
  `USER_ID` int(10) unsigned NOT NULL,
  `AUTHORITY` varchar(45) NOT NULL,
  PRIMARY KEY (`USER_ROLE_ID`),
  KEY `FK_user_roles` (`USER_ID`),
  CONSTRAINT `FK_user_roles` FOREIGN KEY (`USER_ID`) REFERENCES `users` (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

ALTER TABLE `payment_attempts`
  ADD CONSTRAINT `fk_attempt_payment` FOREIGN KEY (`Payment_ID`) REFERENCES `payments` (`Payment_ID`) ON DELETE CASCADE;
ALTER TABLE `refunds`
  ADD CONSTRAINT `fk_refund_payment` FOREIGN KEY (`Payment_ID`) REFERENCES `payments` (`Payment_ID`) ON DELETE CASCADE;

-- Initial data ---------------------------------------------------------------------------------------------------

INSERT IGNORE INTO `lecturer`
  (`Lect_ID`, `Firstname`, `Surname`, `Lecturer_Email`) VALUES
  ('L001', 'Mary', 'Griffin', 'MaryGriff@myCIT.ie'),
  ('L002', 'John', 'Murphy', 'JohnM@myCIT.ie'),
  ('L003', 'David', 'Johnson', 'DaveJohnson2@myCIT.ie');

INSERT IGNORE INTO `student`
  (`Student_ID`, `Firstname`, `Surname`, `Student_Email`) VALUES
  ('R0004444', 'Bill', 'O''Donoghue', 'billodonoghue17@myCIT.ie'),
  ('R0020934', 'Jean', 'Maguire', 'jeanmaguire6@myCIT.ie');

-- Programme coordinators.
INSERT IGNORE INTO `programme`
  (`Programme_ID`, `Num_Years`, `Coord_ID`, `Prog_Year`) VALUES
  ('KCLDC_Y4', 4, 'L002', 4),
  ('KCMSD_Y5', 5, 'L001', 5);

INSERT IGNORE INTO `semester`
  (`Semester_ID`, `Programme_ID`, `StartDate`, `FinishDate`) VALUES
  ('KCLDC_Y4_S1', 'KCLDC_Y4', 'Sept', 'Dec'),
  ('KCLDC_Y4_S2', 'KCLDC_Y4', 'Jan', 'May'),
  ('KCMSD_Y5_S1', 'KCMSD_Y5', 'Jan', 'May'),
  ('KCMSD_Y5_S2', 'KCMSD_Y5', 'Sept', 'Dec');

-- Module lecturer assignments (Lect_ID).
INSERT IGNORE INTO `modules`
  (`Module_ID`, `CRN`, `Name`, `Lect_ID`, `Semester_ID`) VALUES
  ('COMP8016', 22780, 'Business Intelligence', 'L002', 'KCLDC_Y4_S1'),
  ('COMP8016', 24249, 'Business Intelligence', 'L002', 'KCMSD_Y5_S2'),
  ('COMP8038', 23317, 'Cloud Computing with Python', 'L001', 'KCLDC_Y4_S1'),
  ('COMP8040', 24248, 'Cloud Application Frameworks', 'L001', 'KCMSD_Y5_S2');

INSERT IGNORE INTO `registration`
  (`Student_ID`, `CRN`, `Programme_ID`) VALUES
  ('R0020934', 22780, 'KCLDC_Y4'),
  ('R0020934', 23317, 'KCLDC_Y4'),
  ('R0004444', 24248, 'KCMSD_Y5');

-- Development password for all six accounts: 123456
-- BCrypt ($2a$10$...) hash, verified for this password with Spring Security's BCryptPasswordEncoder.
INSERT IGNORE INTO `users`
  (`USER_ID`, `USERNAME`, `PASSWORD`, `ENABLED`) VALUES
  (100, 'L001', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (101, 'R0004444', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (102, 'R0020934', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (103, 'L002', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (104, 'L003', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1),
  (105, 'ADMIN', '$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu', 1);

INSERT IGNORE INTO `user_roles`
  (`USER_ROLE_ID`, `USER_ID`, `AUTHORITY`) VALUES
  (0, 100, 'ROLE_LECTURER'),
  (1, 101, 'ROLE_USER'),
  (2, 102, 'ROLE_USER'),
  (3, 103, 'ROLE_LECTURER'),
  (4, 104, 'ROLE_LECTURER'),
  (5, 105, 'ROLE_ADMIN');

-- One pending sample application (Bill, COMP8040, routed to L001), as in the previous setup script.
INSERT IGNORE INTO `postponements`
  (`Pos_ID`, `Student_ID`, `Lect_ID`, `Programme_ID`, `Module_ID`,
   `Approved`, `Decision_Lect_ID`, `Rejection_Reason`) VALUES
  (1, 'R0004444', 'L001', 'KCMSD_Y5', 'COMP8040', 'False', NULL, NULL);

-- ===== Normalised academic model (kept in step with database/migrations/mysql/V20261228 and V20261229) =====
-- Normalised academic model, stage 2 (MySQL): create the new tables only.
-- Back up first. Purely additive: no existing table, column or row is changed, so the running application
-- keeps working on the legacy tables (programme, semester, modules, registration) until the Stage 6 switch.
-- Apply once, then V20261229__migrate_academic_data.sql. Safe to re-run (IF NOT EXISTS).
-- Design and mapping: implementations/Normalisation-Phase1-Design.md
--
-- New tables are deliberately named differently from the legacy ones. Foreign keys use RESTRICT, not CASCADE:
-- academic records are archived (Archived_At), never deleted, so history stays valid.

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- Reusable module definition. Module_ID is the module code shown to users (for example COMP8016).
CREATE TABLE IF NOT EXISTS `module_catalogue` (
  `Module_ID` varchar(10) NOT NULL,
  `Module_Name` varchar(100) NOT NULL,
  `Description` varchar(1000) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Module_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- The academic calendar is independent of any programme.
CREATE TABLE IF NOT EXISTS `academic_year` (
  `Academic_Year_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Year_Name` varchar(9) NOT NULL,
  `Start_Date` date NOT NULL,
  `End_Date` date NOT NULL,
  PRIMARY KEY (`Academic_Year_ID`),
  UNIQUE KEY `uk_academic_year_name` (`Year_Name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- Programme_ID is intentionally repeated beside Programme_Year_ID: the composite foreign key guarantees the two
-- agree, and it lets the service enforce one active enrolment per student and programme.
CREATE TABLE IF NOT EXISTS `programme_enrollment` (
  `Enrollment_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Student_ID` varchar(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  `Programme_Year_ID` int(11) NOT NULL,
  `Start_Date` date NOT NULL,
  `End_Date` date DEFAULT NULL,
  `Enrollment_Status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`Enrollment_ID`),
  UNIQUE KEY `uk_programme_enrollment` (`Student_ID`,`Programme_ID`,`Start_Date`),
  KEY `programme_enrollment_programme_year` (`Programme_Year_ID`,`Programme_ID`),
  CONSTRAINT `fk_programme_enrollment_student`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_programme_enrollment_year`
    FOREIGN KEY (`Programme_Year_ID`,`Programme_ID`) REFERENCES `programme_year` (`Programme_Year_ID`,`Programme_ID`)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- Stage-bridging links from the unchanged postponement tables to the new model. Pos_ID has no foreign key
-- because postponements is keyed (Pos_ID, Student_ID); history tables follow the same rule. The legacy
-- Lect_ID, Decision_Lect_ID and Programme_ID columns remain as historical snapshots.
CREATE TABLE IF NOT EXISTS `postponement_academic_link` (
  `Pos_ID` int(11) NOT NULL,
  `Registration_ID` int(11) NOT NULL,
  PRIMARY KEY (`Pos_ID`),
  KEY `postponement_academic_link_registration` (`Registration_ID`),
  CONSTRAINT `fk_postponement_link_registration`
    FOREIGN KEY (`Registration_ID`) REFERENCES `module_registration` (`Registration_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `programme_application_link` (
  `Group_ID` int(11) NOT NULL,
  `Enrollment_ID` int(11) NOT NULL,
  PRIMARY KEY (`Group_ID`),
  KEY `programme_application_link_enrollment` (`Enrollment_ID`),
  CONSTRAINT `fk_programme_application_link_group`
    FOREIGN KEY (`Group_ID`) REFERENCES `programme_application` (`Group_ID`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_programme_application_link_enrollment`
    FOREIGN KEY (`Enrollment_ID`) REFERENCES `programme_enrollment` (`Enrollment_ID`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- Kept until the Stage 6 switch is accepted: maps each legacy year-programme code to the real programme and year.
CREATE TABLE IF NOT EXISTS `migration_programme_map` (
  `Legacy_Programme_ID` varchar(20) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  `Year_Number` int(11) NOT NULL,
  PRIMARY KEY (`Legacy_Programme_ID`),
  KEY `migration_programme_map_programme` (`Programme_ID`,`Year_Number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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

-- Integrity: a registration or postponement CRN must be a real module offering (migration V20261230). A key is added
-- only when no row would violate it; otherwise it is skipped with a warning.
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
