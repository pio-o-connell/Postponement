-- Lecturer assignments, programme application grouping, application tracking, history and archiving.
-- Back up the database first. The script is guarded with information_schema checks, so it is safe to
-- re-run and safe on a database already created from the updated DatabaseSetup.sql. It requires
-- add-postponement-decision-details.sql to have been applied. It is never run automatically.
-- Test it on the isolated test database (Create-Postponement-TestDatabase.ps1) before the live one.
USE `spring_project`;

DROP PROCEDURE IF EXISTS `dm_add_column`;
DROP PROCEDURE IF EXISTS `dm_add_index`;
DROP PROCEDURE IF EXISTS `dm_nullable_lecturer_fk`;

DELIMITER $$

-- Adds a column only when it does not exist yet.
CREATE PROCEDURE `dm_add_column`(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl VARCHAR(300))
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl AND COLUMN_NAME = col) THEN
    SET @dm_sql = CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', ddl);
    PREPARE dm_stmt FROM @dm_sql; EXECUTE dm_stmt; DEALLOCATE PREPARE dm_stmt;
  END IF;
END$$

-- Adds a plain index only when no index with that name exists.
CREATE PROCEDURE `dm_add_index`(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(200))
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl AND INDEX_NAME = idx) THEN
    SET @dm_sql = CONCAT('ALTER TABLE `', tbl, '` ADD KEY `', idx, '` (', cols, ')');
    PREPARE dm_stmt FROM @dm_sql; EXECUTE dm_stmt; DEALLOCATE PREPARE dm_stmt;
  END IF;
END$$

-- Makes tbl.col a nullable reference to lecturer(Lect_ID) with ON DELETE SET NULL. The existing foreign
-- key is found by its columns (not by an assumed name); nothing is changed when it is already correct.
CREATE PROCEDURE `dm_nullable_lecturer_fk`(IN tbl VARCHAR(64), IN col VARCHAR(64), IN coltype VARCHAR(40))
BEGIN
  DECLARE fk VARCHAR(64) DEFAULT NULL;
  DECLARE delete_rule VARCHAR(20) DEFAULT NULL;
  SELECT k.CONSTRAINT_NAME, r.DELETE_RULE INTO fk, delete_rule
    FROM information_schema.KEY_COLUMN_USAGE k
    JOIN information_schema.REFERENTIAL_CONSTRAINTS r
      ON r.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA AND r.CONSTRAINT_NAME = k.CONSTRAINT_NAME
     AND r.TABLE_NAME = k.TABLE_NAME
   WHERE k.TABLE_SCHEMA = DATABASE() AND k.TABLE_NAME = tbl AND k.COLUMN_NAME = col
     AND k.REFERENCED_TABLE_NAME = 'lecturer'
   LIMIT 1;
  IF fk IS NULL OR delete_rule <> 'SET NULL' THEN
    IF fk IS NOT NULL THEN
      SET @dm_sql = CONCAT('ALTER TABLE `', tbl, '` DROP FOREIGN KEY `', fk, '`');
      PREPARE dm_stmt FROM @dm_sql; EXECUTE dm_stmt; DEALLOCATE PREPARE dm_stmt;
    END IF;
    SET @dm_sql = CONCAT('ALTER TABLE `', tbl, '` MODIFY `', col, '` ', coltype, ' NULL');
    PREPARE dm_stmt FROM @dm_sql; EXECUTE dm_stmt; DEALLOCATE PREPARE dm_stmt;
    SET @dm_sql = CONCAT('ALTER TABLE `', tbl, '` ADD CONSTRAINT `', tbl, '_lecturer_fk` FOREIGN KEY (`', col,
                         '`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE');
    PREPARE dm_stmt FROM @dm_sql; EXECUTE dm_stmt; DEALLOCATE PREPARE dm_stmt;
  END IF;
END$$

DELIMITER ;

-- 1. Assignments reuse the existing relationships: modules.Lect_ID is the module lecturer and
--    programme.Coord_ID is the programme coordinator. They become nullable so that an assignment
--    can be removed, and deleting a lecturer now unassigns instead of deleting modules/programmes.
CALL `dm_nullable_lecturer_fk`('modules', 'Lect_ID', 'varchar(20)');
CALL `dm_nullable_lecturer_fk`('programme', 'Coord_ID', 'varchar(10)');

-- 2. One parent record per programme postponement. Its module-level records in `postponements`
--    reference it through Group_ID.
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

-- 3. Genuine progression timestamps, the student's reason and grouping/archival fields.
--    Existing rows keep NULL timestamps: no historical event is invented for them.
CALL `dm_add_column`('postponements', 'Application_Type', "varchar(10) NOT NULL DEFAULT 'MODULE'");
CALL `dm_add_column`('postponements', 'Group_ID', 'int(11) DEFAULT NULL');
CALL `dm_add_column`('postponements', 'CRN', 'int(10) DEFAULT NULL');
CALL `dm_add_column`('postponements', 'Reason', 'varchar(1000) DEFAULT NULL');
CALL `dm_add_column`('postponements', 'Submitted_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('postponements', 'Document_Received_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('postponements', 'Decision_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('postponements', 'Withdrawn_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('postponements', 'Archived_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('postponements', 'Archived_By', 'varchar(45) DEFAULT NULL');
CALL `dm_add_index`('postponements', 'postponements_group', '`Group_ID`');

-- 4. Append-only history of submissions, decisions, reassignments, corrections and archival.
--    Pos_ID is deliberately not a foreign key so history survives any later record removal.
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

-- 5. Archiving: records that postponements refer to are hidden instead of deleted, so history is preserved.
CALL `dm_add_column`('student', 'Archived_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('lecturer', 'Archived_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('modules', 'Archived_At', 'datetime DEFAULT NULL');
CALL `dm_add_column`('programme', 'Archived_At', 'datetime DEFAULT NULL');

DROP PROCEDURE IF EXISTS `dm_add_column`;
DROP PROCEDURE IF EXISTS `dm_add_index`;
DROP PROCEDURE IF EXISTS `dm_nullable_lecturer_fk`;
