package com.postponementsystem.context;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import org.junit.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

public class DatabaseSetupScriptsTest {
	@Test
	public void activeEnrolmentUniquenessIsIncludedInSetupResetAndMigrationScripts() throws Exception {
		for (String script : new String[] { "DatabaseSetup-postponement_system_v2.sql",
				"seed-data/Postponement-MySQL-MTU-Reset.sql",
				"database/migrations/mysql/V20270103__unique_active_programme_enrollment.sql" }) {
			String sql = Files.readString(Path.of(script)).toLowerCase().replace("`", "");
			assertTrue(script, sql.contains("uk_active_programme_enrollment"));
			assertTrue(script, Pattern.compile("(?s)upper\\s*\\(\\s*enrollment_status\\s*\\)\\s*=\\s*'active'")
					.matcher(sql).find());
			assertTrue(script, Pattern.compile("(?s)\\(\\s*student_id\\s*,\\s*programme_id\\s*,\\s*active_enrollment\\s*\\)")
					.matcher(sql).find());
		}
		for (String script : new String[] { "DatabaseSetup-postgresql.sql",
				"seed-data/Postponement-PostgreSQL-MTU-Reset.sql",
				"database/migrations/postgresql/V20270103__unique_active_programme_enrollment.sql" }) {
			String sql = Files.readString(Path.of(script)).toLowerCase();
			assertTrue(script, Pattern.compile("(?s)create\\s+unique\\s+index\\s+uk_active_programme_enrollment"
					+ "\\s+on\\s+programme_enrollment\\s*\\(\\s*student_id\\s*,\\s*programme_id\\s*\\)"
					+ "\\s+where\\s+upper\\s*\\(\\s*enrollment_status\\s*\\)\\s*=\\s*'active'")
					.matcher(sql).find());
		}
	}

	@Test
	public void administratorGuardIsIncludedInSetupResetAndMigrationScripts() throws Exception {
		String[] scripts = { "DatabaseSetup-postponement_system_v2.sql", "DatabaseSetup-postgresql.sql",
				"seed-data/Postponement-MySQL-MTU-Reset.sql", "seed-data/Postponement-PostgreSQL-MTU-Reset.sql",
				"database/migrations/mysql/V20270102__add_administrator_change_guard.sql",
				"database/migrations/postgresql/V20270102__add_administrator_change_guard.sql",
				"src/test/resources/test-schema.sql" };
		for (String script : scripts) {
			String sql = Files.readString(Path.of(script));
			Pattern insert = Pattern.compile("(?is)INSERT\\s+(?:IGNORE\\s+)?INTO\\s+`?administrator_change_guard`?"
					+ "\\s*\\(\\s*`?guard_id`?\\s*,\\s*`?revision`?\\s*\\)\\s*VALUES\\s*\\(\\s*1\\s*,\\s*false\\s*\\)");
			assertTrue(script + " is missing the guard row", insert.matcher(sql).find());
		}
	}

	@Test
	public void freshSchemasContainMappedEntityColumns() throws Exception {
		String mysql = Files.readString(Path.of("DatabaseSetup-postponement_system_v2.sql"));
		String postgres = Files.readString(Path.of("DatabaseSetup-postgresql.sql"));
		ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
		var entities = scanner.findCandidateComponents("com.postponementsystem.domain");
		assertTrue("No persistence entities found", !entities.isEmpty());
		for (var bean : entities) {
			Class<?> entity = Class.forName(bean.getBeanClassName());
			Table table = entity.getAnnotation(Table.class);
			assertNotNull(entity.getName() + " needs a table mapping", table);
			String mysqlTable = tableDefinition(mysql, table.name());
			String postgresTable = tableDefinition(postgres, table.name());
			Map<String, String> overrides = new HashMap<>();
			AttributeOverride one = entity.getAnnotation(AttributeOverride.class);
			if (one != null) overrides.put(one.name(), one.column().name());
			AttributeOverrides many = entity.getAnnotation(AttributeOverrides.class);
			if (many != null) {
				for (AttributeOverride override : many.value()) overrides.put(override.name(), override.column().name());
			}
			for (Class<?> type = entity; type != null && type != Object.class; type = type.getSuperclass()) {
				for (Field field : type.getDeclaredFields()) {
					Column column = field.getAnnotation(Column.class);
					JoinColumn join = field.getAnnotation(JoinColumn.class);
					String name = column != null ? overrides.getOrDefault(field.getName(), column.name())
							: join != null ? join.name() : "";
					if (name.isBlank()) continue;
					if (!(entity.getSimpleName().equals("PostponementDocument") && name.equals("Drive_File_ID"))) {
						assertColumn(mysqlTable, table.name(), name, "MySQL");
					}
					assertColumn(postgresTable, table.name(), name, "PostgreSQL");
				}
			}
		}
	}

	@Test
	public void normalisedAcademicModelExistsInSetupScriptsAndMigrations() throws Exception {
		String[] tables = { "academic_programme", "programme_year", "module_catalogue", "programme_module",
				"academic_year", "academic_semester", "module_offering", "programme_enrollment",
				"module_registration", "postponement_academic_link", "programme_application_link",
				"user_account_identity" };
		String[] scripts = { "DatabaseSetup-postponement_system_v2.sql", "DatabaseSetup-postgresql.sql",
				"database/migrations/mysql/V20261228__create_normalised_academic_schema.sql",
				"database/migrations/postgresql/V20261228__create_normalised_academic_schema.sql" };
		for (String script : scripts) {
			String sql = Files.readString(Path.of(script)).toLowerCase();
			for (String table : tables) {
				assertTrue(script + " is missing table " + table,
						sql.contains("create table if not exists " + table + " ")
								|| sql.contains("create table if not exists `" + table + "`"));
			}
		}
	}

	@Test
	public void postgresFreshSetupAndMigrationUseTheSameDuplicateGuard() throws Exception {
		String setup = Files.readString(Path.of("DatabaseSetup-postgresql.sql"));
		String migration = Files.readString(Path.of("add-postponement-duplicate-guard-postgresql.sql"));
		String reset = Files.readString(Path.of("seed-data/Postponement-PostgreSQL-MTU-Reset.sql"));
		Pattern function = Pattern.compile("(?s)CREATE FUNCTION guard_pending_postponement\\(\\).*?\\$\\$;");
		Matcher fresh = function.matcher(setup);
		Matcher existing = function.matcher(migration);
		Matcher resetFunction = function.matcher(reset);
		assertTrue("Missing duplicate guard in PostgreSQL setup", fresh.find());
		assertTrue("Missing duplicate guard in PostgreSQL migration", existing.find());
		assertTrue("Missing duplicate guard in PostgreSQL reset", resetFunction.find());
		assertEquals(existing.group(), fresh.group());
		assertEquals(fresh.group().replace("\r\n", "\n"), resetFunction.group().replace("\r\n", "\n"));
		assertTrue(setup.contains("CREATE TRIGGER postponement_pending_guard"));
		String trigger = "BEFORE INSERT OR UPDATE OF Student_ID, Module_ID, Programme_ID, Approved, "
				+ "Archived_At, Group_ID, Application_Type";
		assertTrue(setup.contains(trigger));
		assertTrue(reset.contains(trigger));
	}

	@Test
	public void mysqlResetUsesUtf8Mb4AndPendingSubmissionGuard() throws Exception {
		String setup = Files.readString(Path.of("DatabaseSetup-postponement_system_v2.sql"));
		String reset = Files.readString(Path.of("seed-data/Postponement-MySQL-MTU-Reset.sql"));
		assertTrue("MySQL setup must use utf8mb4", setup.contains("utf8mb4"));
		assertTrue("MySQL reset must use utf8mb4", reset.contains("utf8mb4"));
		assertTrue("MySQL setup must specify Unicode case/accent-insensitive collation",
				setup.contains("utf8mb4_unicode_ci"));
		assertTrue("MySQL reset must specify Unicode case/accent-insensitive collation",
				reset.contains("utf8mb4_unicode_ci"));
		assertTrue("MySQL setup is missing the submission guard table",
				setup.contains("postponement_submission_guard"));
		assertTrue("MySQL reset is missing the submission guard table",
				reset.contains("postponement_submission_guard"));
		assertTrue("MySQL setup is missing insert trigger",
				setup.contains("postponement_pending_guard_insert"));
		assertTrue("MySQL reset is missing insert trigger",
				reset.contains("postponement_pending_guard_insert"));
		assertTrue("MySQL setup is missing Drive_File_ID",
				setup.contains("`Drive_File_ID` varchar(255)"));
		assertTrue("MySQL reset is missing Drive_File_ID",
				reset.contains("`Drive_File_ID` varchar(255)"));
		assertTrue("MySQL guard must toggle Revision rather than increment",
				setup.contains("ON DUPLICATE KEY UPDATE `Revision` = NOT `Revision`"));
		assertTrue("MySQL guard is missing the student-row lock",
				setup.contains("SELECT `Student_ID` INTO locked_student_id"));
		assertTrue("MySQL guard is missing locking conflict reads",
				setup.contains("LIMIT 1\n      FOR UPDATE"));
		for (String script : new String[] { setup, reset }) {
			Matcher insert = Pattern.compile("(?s)CREATE TRIGGER `postponement_pending_guard_insert`.*?END//")
					.matcher(script);
			Matcher update = Pattern.compile("(?s)CREATE TRIGGER `postponement_pending_guard_update`.*?END//")
					.matcher(script);
			assertTrue("Missing MySQL insert guard", insert.find());
			assertTrue("Missing MySQL update guard", update.find());
			assertFalse("MySQL insert guard must not reference OLD", insert.group().contains("OLD."));
			assertTrue("MySQL insert guard must check pending applications",
					insert.group().contains("IF UPPER(NEW.`Approved`) = 'FALSE' AND NEW.`Archived_At` IS NULL THEN"));
			for (String column : new String[] { "Student_ID", "Module_ID", "Programme_ID", "Approved",
					"Archived_At", "Group_ID", "Application_Type" }) {
				assertTrue("MySQL update guard is missing change detection for " + column,
						update.group().contains("NEW.`" + column + "` <=> OLD.`" + column + "`"));
			}
		}
		assertTrue("MySQL setup has corrupt DATA9003 title",
				setup.contains("Research Project – Data Science"));
		assertTrue("MySQL reset has corrupt DATA9003 title",
				reset.contains("Research Project – Data Science"));
	}

	@Test
	public void developmentFixturesMatchAcrossDatabases() throws Exception {
		String mysql = Files.readString(Path.of("DatabaseSetup-postponement_system_v2.sql"));
		String postgres = Files.readString(Path.of("DatabaseSetup-postgresql.sql"));
		for (String table : new String[] { "lecturer", "student", "academic_programme", "programme_year",
				"module_catalogue", "programme_module", "academic_year", "academic_semester", "module_offering",
				"programme_enrollment", "module_registration", "users", "user_roles" }) {
			Pattern insert = Pattern.compile("(?is)INSERT\\s+(?:IGNORE\\s+)?INTO\\s+`?"
					+ Pattern.quote(table) + "`?\\s*\\((.*?)\\)\\s*VALUES\\s*(.*?);");
			Matcher mysqlInsert = insert.matcher(mysql);
			Matcher postgresInsert = insert.matcher(postgres);
			assertTrue("Missing MySQL fixture for " + table, mysqlInsert.find());
			assertTrue("Missing PostgreSQL fixture for " + table, postgresInsert.find());
			assertEquals(table + " fixture columns differ",
					normalizeSql(mysqlInsert.group(1)), normalizeSql(postgresInsert.group(1)));
			String mysqlValues = normalizeSql(mysqlInsert.group(2));
			String postgresValues = normalizeSql(postgresInsert.group(2));
			if (table.equals("users")) postgresValues = postgresValues.replace(",true)", ",1)");
			assertEquals(table + " fixture values differ", mysqlValues, postgresValues);
		}
	}

	private String normalizeSql(String sql) {
		StringBuilder normalized = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < sql.length(); i++) {
			char character = sql.charAt(i);
			if (character == '\'') {
				if (quoted && i + 1 < sql.length() && sql.charAt(i + 1) == '\'') {
					normalized.append("''");
					i++;
					continue;
				}
				quoted = !quoted;
			}
			if (quoted || (!Character.isWhitespace(character) && character != '`')) {
				normalized.append(quoted ? character : Character.toLowerCase(character));
			}
		}
		return normalized.toString();
	}

	private String tableDefinition(String sql, String name) {
		Pattern pattern = Pattern.compile("(?ims)^\\s*CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?`?"
				+ Pattern.quote(name) + "`?\\s*\\((.*?)^\\s*\\)\\s*(?:ENGINE\\s*=[^;]*)?;");
		Matcher matcher = pattern.matcher(sql);
		assertTrue("Missing setup table " + name, matcher.find());
		return matcher.group(1);
	}

	private void assertColumn(String definition, String table, String column, String database) {
		Pattern pattern = Pattern.compile("(?im)^\\s*`?" + Pattern.quote(column) + "`?\\s+");
		assertTrue(database + " setup is missing " + table + "." + column, pattern.matcher(definition).find());
	}
}
