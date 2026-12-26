-- MySQL dump 10.13  Distrib 5.7.44, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: postponement_system_v2
-- ------------------------------------------------------
-- Server version	5.7.44-log

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `lecturer`
--

DROP TABLE IF EXISTS `lecturer`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `lecturer` (
  `Lect_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Lecturer_Email` varchar(30) NOT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Lect_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `lecturer`
--

LOCK TABLES `lecturer` WRITE;
/*!40000 ALTER TABLE `lecturer` DISABLE KEYS */;
INSERT INTO `lecturer` VALUES ('L001','Mary','Griffin','MaryGriff@myCIT.ie',NULL),('L002','John','Murphy','JohnM@myCIT.ie',NULL),('L003','David','Johnson','DaveJohnson2@myCIT.ie',NULL);
/*!40000 ALTER TABLE `lecturer` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `modules`
--

DROP TABLE IF EXISTS `modules`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `modules` (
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
  CONSTRAINT `modules_ibfk_1` FOREIGN KEY (`Lect_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT `modules_ibfk_2` FOREIGN KEY (`Semester_ID`) REFERENCES `semester` (`Semester_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `modules`
--

LOCK TABLES `modules` WRITE;
/*!40000 ALTER TABLE `modules` DISABLE KEYS */;
INSERT INTO `modules` VALUES ('COMP8016',22780,'Business Intelligence','L001','KCLDC_Y4_S1',NULL),('COMP8016',24249,'Business Intelligence','L001','KCMSD_Y5_S2',NULL),('COMP8038',23317,'Cloud Computing with Python','L001','KCLDC_Y4_S1',NULL),('COMP8040',24248,'Cloud Application Frameworks','L001','KCMSD_Y5_S2',NULL);
/*!40000 ALTER TABLE `modules` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `postponement_history`
--

DROP TABLE IF EXISTS `postponement_history`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `postponement_history` (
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `postponement_history`
--

LOCK TABLES `postponement_history` WRITE;
/*!40000 ALTER TABLE `postponement_history` DISABLE KEYS */;
INSERT INTO `postponement_history` VALUES (1,1,'DECIDED','L001','Pending','Approved',NULL,'2026-12-23 22:36:55');
/*!40000 ALTER TABLE `postponement_history` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `postponements`
--

DROP TABLE IF EXISTS `postponements`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `postponements` (
  `Pos_ID` int(11) NOT NULL AUTO_INCREMENT,
  `Student_ID` varchar(10) NOT NULL,
  `Lect_ID` varchar(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  `Module_ID` varchar(10) NOT NULL,
  `Approved` varchar(10) NOT NULL DEFAULT 'False',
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
  `Version` bigint(20) NOT NULL DEFAULT '0',
  PRIMARY KEY (`Pos_ID`,`Student_ID`),
  KEY `Student_ID` (`Student_ID`),
  KEY `Programme_ID` (`Programme_ID`),
  KEY `Module_ID` (`Module_ID`),
  KEY `Lect_ID` (`Lect_ID`),
  KEY `postponements_group` (`Group_ID`),
  CONSTRAINT `postponements_ibfk_2` FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `postponements_ibfk_3` FOREIGN KEY (`Module_ID`) REFERENCES `modules` (`Module_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `postponements_ibfk_4` FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `postponements`
--

LOCK TABLES `postponements` WRITE;
/*!40000 ALTER TABLE `postponements` DISABLE KEYS */;
INSERT INTO `postponements` VALUES (1,'R0004444','L001','KCMSD_Y5','COMP8040','True','L001',NULL,'MODULE',NULL,NULL,NULL,NULL,NULL,'2026-12-23 22:36:55',NULL,NULL,NULL,0);
/*!40000 ALTER TABLE `postponements` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `programme`
--

DROP TABLE IF EXISTS `programme`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `programme` (
  `Programme_ID` varchar(20) NOT NULL,
  `Num_Years` int(11) NOT NULL,
  `Coord_ID` varchar(10) DEFAULT NULL,
  `Prog_Year` int(11) NOT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Programme_ID`),
  KEY `Coord_ID` (`Coord_ID`),
  CONSTRAINT `programme_ibfk_1` FOREIGN KEY (`Coord_ID`) REFERENCES `lecturer` (`Lect_ID`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `programme`
--

LOCK TABLES `programme` WRITE;
/*!40000 ALTER TABLE `programme` DISABLE KEYS */;
INSERT INTO `programme` VALUES ('KCLDC_Y4',4,'L002',4,NULL),('KCLDC_Y6_Y1',2,'L002',1,NULL),('KCLDC_Y6_Y2',2,'L002',2,NULL),('KCMSD_Y5',5,'L001',5,NULL);
/*!40000 ALTER TABLE `programme` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `programme_application`
--

DROP TABLE IF EXISTS `programme_application`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `programme_application` (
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `programme_application`
--

LOCK TABLES `programme_application` WRITE;
/*!40000 ALTER TABLE `programme_application` DISABLE KEYS */;
/*!40000 ALTER TABLE `programme_application` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `registration`
--

DROP TABLE IF EXISTS `registration`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `registration` (
  `Student_ID` varchar(10) NOT NULL,
  `CRN` int(10) NOT NULL,
  `Programme_ID` varchar(20) NOT NULL,
  PRIMARY KEY (`Student_ID`,`CRN`),
  KEY `CRN` (`CRN`),
  KEY `Programme_ID` (`Programme_ID`),
  CONSTRAINT `registration_ibfk_1` FOREIGN KEY (`Student_ID`) REFERENCES `student` (`Student_ID`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `registration_ibfk_2` FOREIGN KEY (`CRN`) REFERENCES `modules` (`CRN`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `registration_ibfk_3` FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `registration`
--

LOCK TABLES `registration` WRITE;
/*!40000 ALTER TABLE `registration` DISABLE KEYS */;
INSERT INTO `registration` VALUES ('R0020934',22780,'KCLDC_Y4'),('R0020934',23317,'KCLDC_Y4'),('R0004444',24248,'KCMSD_Y5');
/*!40000 ALTER TABLE `registration` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `semester`
--

DROP TABLE IF EXISTS `semester`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `semester` (
  `Semester_ID` varchar(20) NOT NULL,
  `Programme_ID` varchar(20) DEFAULT NULL,
  `StartDate` enum('Sept','Jan') NOT NULL,
  `FinishDate` enum('Dec','May') NOT NULL,
  PRIMARY KEY (`Semester_ID`),
  KEY `Programme_ID` (`Programme_ID`),
  CONSTRAINT `semester_ibfk_2` FOREIGN KEY (`Programme_ID`) REFERENCES `programme` (`Programme_ID`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `semester`
--

LOCK TABLES `semester` WRITE;
/*!40000 ALTER TABLE `semester` DISABLE KEYS */;
INSERT INTO `semester` VALUES ('KCLDC_Y4_S1','KCLDC_Y4','Sept','Dec'),('KCLDC_Y4_S2','KCLDC_Y4','Jan','May'),('KCLDC_Y6_Y1_S1','KCLDC_Y6_Y1','Jan','May'),('KCLDC_Y6_Y1_S2','KCLDC_Y6_Y1','Sept','Dec'),('KCLDC_Y6_Y2_S1','KCLDC_Y6_Y2','Jan','May'),('KCLDC_Y6_Y2_S2','KCLDC_Y6_Y2','Sept','Dec'),('KCMSD_Y5_S1','KCMSD_Y5','Jan','May'),('KCMSD_Y5_S2','KCMSD_Y5','Sept','Dec');
/*!40000 ALTER TABLE `semester` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `student`
--

DROP TABLE IF EXISTS `student`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `student` (
  `Student_ID` varchar(10) NOT NULL,
  `Firstname` varchar(20) NOT NULL,
  `Surname` varchar(30) NOT NULL,
  `Student_Email` varchar(30) DEFAULT NULL,
  `Archived_At` datetime DEFAULT NULL,
  PRIMARY KEY (`Student_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `student`
--

LOCK TABLES `student` WRITE;
/*!40000 ALTER TABLE `student` DISABLE KEYS */;
INSERT INTO `student` VALUES ('R0004444','Bill','O\'Donoghue','billodonoghue17@myCIT.ie',NULL),('R0020934','Jean','Maguire','jeanmaguire6@myMTU.ie',NULL);
/*!40000 ALTER TABLE `student` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_roles`
--

DROP TABLE IF EXISTS `user_roles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `user_roles` (
  `USER_ROLE_ID` int(10) unsigned NOT NULL,
  `USER_ID` int(10) unsigned NOT NULL,
  `AUTHORITY` varchar(45) NOT NULL,
  PRIMARY KEY (`USER_ROLE_ID`),
  KEY `FK_user_roles` (`USER_ID`),
  CONSTRAINT `FK_user_roles` FOREIGN KEY (`USER_ID`) REFERENCES `users` (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_roles`
--

LOCK TABLES `user_roles` WRITE;
/*!40000 ALTER TABLE `user_roles` DISABLE KEYS */;
INSERT INTO `user_roles` VALUES (0,100,'ROLE_LECTURER'),(1,101,'ROLE_USER'),(2,102,'ROLE_USER'),(3,103,'ROLE_LECTURER'),(4,104,'ROLE_LECTURER'),(5,105,'ROLE_ADMIN');
/*!40000 ALTER TABLE `user_roles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `users` (
  `USER_ID` int(10) unsigned NOT NULL,
  `USERNAME` varchar(45) NOT NULL,
  `PASSWORD` varchar(100) NOT NULL,
  `ENABLED` tinyint(1) NOT NULL,
  PRIMARY KEY (`USER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (100,'L001','$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu',1),(101,'R0004444','$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu',1),(102,'R0020934','$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu',1),(103,'L002','$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu',1),(104,'L003','$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu',1),(105,'ADMIN','$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu',1);
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-26  2:46:34
