-- Postponement development database installation.
-- This script creates missing objects and inserts seed records without overwriting existing rows.
-- It does not drop an existing database or existing records.

CREATE DATABASE IF NOT EXISTS `spring_project`
  CHARACTER SET utf8;

USE `spring_project`;

CREATE TABLE IF NOT EXISTS `postponements` (
  `Pos_ID` int(11) NOT NULL,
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
  `Archived_By` varchar(45) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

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
  UNIQUE KEY `uk_payment_application` (`Application_Type`,`Application_ID`)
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
  UNIQUE KEY `uk_attempt_idempotency` (`Idempotency_Key`)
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
  PRIMARY KEY (`Refund_ID`)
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
  UNIQUE KEY `uk_stripe_event` (`Stripe_Event_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `lecturer` (
  `Lect_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Lecturer_Email` varchar(30) NOT NULL,
  `Archived_At` datetime DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `modules` (
  `Module_ID` varchar(10) NOT NULL,
  `CRN` int(10) NOT NULL,
  `Name` varchar(45) NOT NULL,
  `Lect_ID` varchar(20) DEFAULT NULL,
  `Semester_ID` varchar(20) NOT NULL,
  `Archived_At` datetime DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `programme` (
  `Programme_ID` varchar(20) NOT NULL,
  `Num_Years` int(11) NOT NULL,
  `Coord_ID` varchar(10) DEFAULT NULL,
  `Prog_Year` int(11) NOT NULL,
  `Archived_At` datetime DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `registration` (
  `Student_ID` varchar(10) NOT NULL,
  `CRN` int(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `semester` (
  `Semester_ID` varchar(20) NOT NULL,
  `Programme_ID` varchar(20) DEFAULT NULL,
  `StartDate` enum('Sept','Jan') NOT NULL,
  `FinishDate` enum('Dec','May') NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `student` (
  `Student_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Student_Email` varchar(30) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `users` (
  `USER_ID` INT(10) UNSIGNED NOT NULL,
  `USERNAME` VARCHAR(45) NOT NULL,
  `PASSWORD` VARCHAR(100) NOT NULL,
  `ENABLED` tinyint(1) NOT NULL,
  PRIMARY KEY (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS `user_roles` (
  `USER_ROLE_ID` INT(10) UNSIGNED NOT NULL,
  `USER_ID` INT(10) UNSIGNED NOT NULL,
  `AUTHORITY` VARCHAR(45) NOT NULL,
  PRIMARY KEY (`USER_ROLE_ID`),
  KEY `FK_user_roles` (`USER_ID`),
  CONSTRAINT `FK_user_roles` FOREIGN KEY (`USER_ID`) REFERENCES `users` (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

ALTER TABLE `postponements`
  ADD PRIMARY KEY (`Pos_ID`,`Student_ID`),
  ADD KEY `Student_ID` (`Student_ID`),
  ADD KEY `Programme_ID` (`Programme_ID`),
  ADD KEY `Module_ID` (`Module_ID`),
  ADD KEY `Lect_ID` (`Lect_ID`);

ALTER TABLE `lecturer`
  ADD PRIMARY KEY (`Lect_ID`);

ALTER TABLE `modules`
  ADD PRIMARY KEY (`Module_ID`,`CRN`),
  ADD UNIQUE KEY `CRN` (`CRN`),
  ADD KEY `Lect_ID` (`Lect_ID`),
  ADD KEY `Semester_ID` (`Semester_ID`);

ALTER TABLE `programme`
  ADD PRIMARY KEY (`Programme_ID`),
  ADD KEY `Coord_ID` (`Coord_ID`);

ALTER TABLE `registration`
  ADD PRIMARY KEY (`Student_ID`,`CRN`),
  ADD KEY `CRN` (`CRN`),
  ADD KEY `Programme_ID` (`Programme_ID`);

ALTER TABLE `semester`
  ADD PRIMARY KEY (`Semester_ID`),
  ADD KEY `Programme_ID` (`Programme_ID`);

ALTER TABLE `student`
  ADD PRIMARY KEY (`Student_ID`);

ALTER TABLE `postponements`
  MODIFY `Pos_ID` int(11) NOT NULL AUTO_INCREMENT,
  AUTO_INCREMENT=782;

ALTER TABLE `postponements`
  ADD CONSTRAINT `postponements_ibfk_2`
    FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  ADD CONSTRAINT `postponements_ibfk_3`
    FOREIGN KEY (`Module_ID`) REFERENCES `modules` (`Module_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  ADD CONSTRAINT `postponements_ibfk_4`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE `modules`
  ADD CONSTRAINT `modules_ibfk_1`
    FOREIGN KEY (`Lect_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE,
  ADD CONSTRAINT `modules_ibfk_2`
    FOREIGN KEY (`Semester_ID`) REFERENCES `semester` (`Semester_ID`) ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE `programme`
  ADD CONSTRAINT `programme_ibfk_1`
    FOREIGN KEY (`Coord_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE;

ALTER TABLE `registration`
  ADD CONSTRAINT `registration_ibfk_1`
    FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  ADD CONSTRAINT `registration_ibfk_2`
    FOREIGN KEY (`CRN`) REFERENCES `modules` (`CRN`) ON DELETE CASCADE ON UPDATE CASCADE,
  ADD CONSTRAINT `registration_ibfk_3`
    FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE `semester`
  ADD CONSTRAINT `semester_ibfk_2`
    FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE;

INSERT IGNORE INTO `lecturer`
  (`Lect_ID`, `Firstname`, `Surname`, `Lecturer_Email`) VALUES
  ('L001', 'Mary', 'Griffin', 'MaryGriff@myCIT.ie'),
  ('L002', 'John', 'Murphy', 'JohnM@myCIT.ie'),
  ('L003', 'David', 'Johnson', 'DaveJohnson2@myCIT.ie');

INSERT IGNORE INTO `student`
  (`Student_ID`, `Firstname`, `Surname`, `Student_Email`) VALUES
  ('R0004444', 'Bill', 'O''Donoghue', 'billodonoghue17@myCIT.ie'),
  ('R0020934', 'Jean', 'Maguire', 'jeanmaguire6@myCIT.ie');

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
-- Hash generated and verified by the Spring Security 3.2.5 BCryptPasswordEncoder.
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

INSERT IGNORE INTO `postponements`
  (`Pos_ID`, `Student_ID`, `Lect_ID`, `Programme_ID`, `Module_ID`,
   `Approved`, `Decision_Lect_ID`, `Rejection_Reason`) VALUES
  (1, 'R0004444', 'L001', 'KCMSD_Y5', 'COMP8040', 'False', NULL, NULL);
