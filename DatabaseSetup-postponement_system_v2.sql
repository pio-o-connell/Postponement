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
