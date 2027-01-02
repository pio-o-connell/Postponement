-- Stop application writers and back up the database before applying this migration.
CREATE TABLE IF NOT EXISTS `administrator_change_guard` (
  `guard_id` smallint NOT NULL,
  `revision` boolean NOT NULL DEFAULT false,
  PRIMARY KEY (`guard_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO `administrator_change_guard` (`guard_id`, `revision`) VALUES (1, false);
