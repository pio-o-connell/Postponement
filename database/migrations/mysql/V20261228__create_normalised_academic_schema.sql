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
