package com.postponementsystem.context;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;

import org.junit.Assume;
import org.junit.Test;
import org.springframework.core.io.FileSystemResourceLoader;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockServletContext;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.support.XmlWebApplicationContext;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.service.AcademicStructureService;
import com.postponementsystem.repository.UserAccountDAO;

public class PostgresqlCompatibilityTest {

    @Test
    public void applicationUsesPostgresqlForAccountsAndPostponements() {
        String databaseUrl = System.getenv("POSTPONEMENT_POSTGRES_TEST_URL");
        Assume.assumeTrue("Set POSTPONEMENT_POSTGRES_TEST_URL only for a disposable PostgreSQL database",
                databaseUrl != null && !databaseUrl.isEmpty());

        XmlWebApplicationContext context = new XmlWebApplicationContext();
        context.setEnvironment(new MockEnvironment().withProperty("DATABASE_URL", databaseUrl));
        context.setServletContext(new MockServletContext(
                new File("src/main/webapp").getAbsolutePath(), new FileSystemResourceLoader()));
        context.setConfigLocations("/WEB-INF/root-context.xml", "/WEB-INF/spring-security.xml");
        try {
            context.refresh();
            JdbcTemplate jdbc = new JdbcTemplate(context.getBean("dataSource", javax.sql.DataSource.class));
            PostponementDAO postponements = context.getBean(PostponementDAO.class);
            UserAccountDAO accounts = context.getBean(UserAccountDAO.class);
            UserDetailsService users = context.getBean("jdbcUserDetailsService", UserDetailsService.class);
            JpaTransactionManager transactionManager = context.getBean("transactionManager", JpaTransactionManager.class);
            TransactionTemplate transaction = new TransactionTemplate(transactionManager);
            transaction.execute(status -> {
                status.setRollbackOnly();
                jdbc.update("insert into lecturer (Lect_ID, Firstname, Surname, Lecturer_Email) values (?, ?, ?, ?)",
                        "TESTL", "Test", "Lecturer", "lecturer@example.test");
                jdbc.update("insert into student (Student_ID, Firstname, Surname) values (?, ?, ?)",
                        "TESTS", "Test", "Student");
                AcademicStructureService academic = context.getBean(AcademicStructureService.class);
                academic.createProgramme("TESTPROG", "Test programme", 1, "TESTL");
                academic.addModuleToProgramme("TESTPROG", "TESTMOD", "Test module");
                academic.createAcademicYear("2099/00", java.time.LocalDate.of(2099, 9, 1), java.time.LocalDate.of(2100, 8, 31));
                academic.createSemester("2099/00", 1, java.time.LocalDate.of(2099, 9, 1), java.time.LocalDate.of(2099, 12, 20));
                academic.createOffering("TESTPROG", 1, "TESTMOD", "2099/00", 1, 90001, "TESTL");
                academic.createOffering("TESTPROG", 1, "TESTMOD", "2099/00", 1, 90002, "TESTL");
                academic.enrol("TESTS", "TESTPROG", 1, java.time.LocalDate.of(2099, 9, 1));
                academic.register("TESTS", "TESTPROG", 90001);

                int userId = accounts.createUser("TESTS", "{noop}test-only", true);
                accounts.replaceRoles(userId, Collections.singletonList("ROLE_USER"));
                assertTrue(accounts.getUser(userId).isEnabled());
                assertEquals("ROLE_USER", users.loadUserByUsername("tests").getAuthorities().iterator().next().getAuthority());
                assertEquals(userId, accounts.findByUsername("tests").getUserId());
                assertNull(accounts.findByUsername("different"));
                assertEquals(0, jdbc.queryForObject(
                        "select count(*) from users where USERNAME = ? and PASSWORD = ?",
                        Integer.class, "tests", "{NOOP}test-only").intValue());

                int id = postponements.createModulePostponementGetId("TESTS", "TESTMOD", 90001, "Test reason", null);
                Postponement stored = postponements.getPostponement(id);
                assertTrue(id >= 782);
                assertEquals("TESTS", stored.getStudentId());
                assertEquals("TESTMOD", stored.getModuleId());
                assertEquals("Test reason", stored.getReason());
                assertNotNull(stored.getSubmittedAt());
                assertEquals(1, postponements.listPostponementDetailsByStudent("tests").size());
                assertEquals(0, postponements.listPendingPostponementDetailsByLecturer("testl").size());
                jdbc.update("insert into payments (Application_ID, Application_Type, Student_ID, Amount_Minor, "
                                + "Payment_Status, Created_At, Paid_At, Updated_At) "
                                + "values (?, 'MODULE', 'TESTS', 5000, 'SUCCEEDED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                        id);
                assertEquals(1, postponements.listPendingPostponementDetailsByLecturer("testl").size());
                assertEquals("TESTPROG", academic.offeringByCrn(90001).programmeCode());

                jdbc.update("update postponements set Approved = 'True' where Pos_ID = ?", id);
                int programmePostponement = postponements.createProgrammePostponementGetId("TESTS", "TESTPROG_Y1", "Test").get(0);
                assertNotNull(postponements.getProgrammeApplication(postponements.getPostponement(programmePostponement).getGroupId()));
                jdbc.update("update postponements set Approved = 'True' where Student_ID = ?", "TESTS");
                return null;
            });
        } finally {
            context.close();
        }
    }
}
