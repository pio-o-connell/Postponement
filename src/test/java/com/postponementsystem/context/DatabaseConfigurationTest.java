package com.postponementsystem.context;

import java.io.File;
import java.net.URL;
import java.sql.DriverManager;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.persistence.LockModeType;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.core.io.FileSystemResourceLoader;
import com.postponementsystem.repository.HerokuDataSourceFactory;
import com.postponementsystem.repository.MySQL57Dialect;
import com.postponementsystem.domain.Student;
import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.academic.AcademicProgramme;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.support.XmlWebApplicationContext;

import com.google.api.client.http.ByteArrayContent;
import com.google.api.services.drive.Drive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.postponementsystem.service.GoogleDriveDocumentStorage;

public class DatabaseConfigurationTest {

    @Test
    public void driveConfigurationIsRequiredOnlyOnHeroku() throws Exception {
        assertFalse(new GoogleDriveDocumentStorage(new MockEnvironment()).isEnabled());
        MockEnvironment heroku = new MockEnvironment().withProperty("DYNO", "web.1")
                .withProperty("DATABASE_URL", "postgres://user:password@db.example:5432/postponement");
        assertThrows(IllegalStateException.class, () -> new GoogleDriveDocumentStorage(heroku));
        heroku.withProperty("GOOGLE_DRIVE_FOLDER_ID", "test-folder")
                .withProperty("GOOGLE_OAUTH_CLIENT_ID", "test-client")
                .withProperty("GOOGLE_OAUTH_CLIENT_SECRET", "test-secret")
                .withProperty("GOOGLE_OAUTH_REFRESH_TOKEN", "test-token");
        GoogleDriveDocumentStorage storage = new GoogleDriveDocumentStorage(heroku);
        assertTrue(storage.isEnabled());
        Drive drive = (Drive) ReflectionTestUtils.getField(storage, "drive");
        Drive.Files.Create upload = drive.files().create(new com.google.api.services.drive.model.File().setName("test.pdf"),
                new ByteArrayContent("application/pdf", new byte[] { 1 })).setSupportsAllDrives(true);
        assertTrue(upload.getSupportsAllDrives());
    }

    @Test
    public void herokuStartsWithoutLocalProperties() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgres://user:password@db.example:5432/postponement")
                .withProperty("jdbc.driverClassName", "invalid.local.Driver");
        XmlWebApplicationContext context = createContext(environment);
        try {
            context.refresh();
            HerokuDataSourceFactory dataSource = context.getBean("dataSource", HerokuDataSourceFactory.class);
            assertEquals("jdbc:postgresql://db.example:5432/postponement", dataSource.getUrl());
            assertEquals("user", dataSource.getUsername());
            assertEquals("password", dataSource.getPassword());
            assertEquals("org.hibernate.dialect.PostgreSQLDialect",
                    context.getBean(jakarta.persistence.EntityManagerFactory.class)
                            .unwrap(SessionFactoryImplementor.class).getJdbcServices().getDialect().getClass().getName());
        } finally {
            context.close();
        }
    }

    @Test
    public void herokuPreservesConnectionOptionsAndEncodedCredentials() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://test%3Auser:p%3Aa%2Bss@db.example/postponement?sslmode=require");
        XmlWebApplicationContext context = createContext(environment);
        try {
            context.refresh();
            HerokuDataSourceFactory dataSource = context.getBean("dataSource", HerokuDataSourceFactory.class);
            assertEquals("jdbc:postgresql://db.example/postponement?sslmode=require", dataSource.getUrl());
            assertEquals("test:user", dataSource.getUsername());
            assertEquals("p:a+ss", dataSource.getPassword());
        } finally {
            context.close();
        }
    }

    @Test
    public void localConfigurationStillWorks() {
        assertLocalConfiguration("com.mysql.cj.jdbc.Driver");
    }

    @Test
    public void legacyMysqlDriverClassStillWorks() {
        assertLocalConfiguration("com.mysql.jdbc.Driver");
    }

    @Test
    public void mysql57SubmissionUsesCompatiblePessimisticLockSql() throws Exception {
        String url = "jdbc:hsqldb:mem:mysql57_lock_test";
        try (var connection = DriverManager.getConnection(url, "sa", "");
                var statement = connection.createStatement()) {
            statement.execute("create table student (Student_ID varchar(10) primary key, Archived_At timestamp, "
                    + "Student_Email varchar(30), Firstname varchar(20), Surname varchar(30))");
            statement.execute("insert into student (Student_ID, Firstname, Surname) values ('student', 'Test', 'User')");
            statement.execute("create table payments (Payment_ID bigint primary key, Application_ID bigint, "
                    + "Application_Type varchar(20), Student_ID varchar(10), Amount_Minor bigint, Currency varchar(3), "
                    + "Payment_Status varchar(30), Lecturer_Notification_Status varchar(20), Stripe_Payment_Intent_ID varchar(255), "
                    + "Created_At timestamp, Paid_At timestamp, Updated_At timestamp)");
            statement.execute("insert into payments (Payment_ID, Application_ID, Application_Type, Student_ID, "
                    + "Amount_Minor, Currency, Payment_Status) values (1, 1, 'MODULE', 'student', 5000, 'EUR', 'PENDING')");
            statement.execute("create table academic_programme (Programme_ID varchar(20) primary key, "
                    + "Programme_Name varchar(100), Num_Years integer, Coordinator_ID varchar(10), Archived_At timestamp)");
            statement.execute("insert into academic_programme (Programme_ID, Programme_Name, Num_Years) "
                    + "values ('TEST', 'Test', 1)");
        }
        AtomicReference<String> captured = new AtomicReference<>();
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url", url)
                .applySetting("hibernate.connection.username", "sa")
                .applySetting("hibernate.connection.password", "")
                .applySetting("hibernate.connection.driver_class", "org.hsqldb.jdbc.JDBCDriver")
                .applySetting("hibernate.dialect", MySQL57Dialect.class.getName())
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .applySetting("hibernate.session_factory.statement_inspector", (StatementInspector) sql -> {
                    if (sql.toLowerCase().contains(" for update"))
                        captured.set(sql.toLowerCase());
                    return sql;
                })
                .build();
        try (var factory = new MetadataSources(registry).addAnnotatedClass(Student.class)
                    .addAnnotatedClass(Payment.class).addAnnotatedClass(AcademicProgramme.class)
                    .addAnnotatedClass(Lecturer.class).buildMetadata().buildSessionFactory();
                var session = factory.openSession()) {
            var transaction = session.beginTransaction();
            session.find(Student.class, "student", LockModeType.PESSIMISTIC_WRITE);
            assertTrue(captured.get().contains(" for update"));
            assertFalse(captured.get().contains(" for update of "));
            session.find(Payment.class, 1L, LockModeType.PESSIMISTIC_WRITE);
            assertTrue(captured.get().contains(" for update"));
            assertFalse(captured.get().contains(" for update of "));
            session.clear();
            Payment payment = session.find(Payment.class, 1L);
            session.refresh(payment, LockModeType.PESSIMISTIC_WRITE);
            assertTrue(captured.get().contains(" for update"));
            assertFalse(captured.get().contains(" for update of "));
            captured.set(null);
            session.find(AcademicProgramme.class, "TEST", LockModeType.PESSIMISTIC_WRITE);
            assertTrue(captured.get().contains(" for update"));
            assertFalse(captured.get().contains(" for update of "));
            transaction.rollback();
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private void assertLocalConfiguration(String driverClassName) {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("jdbc.driverClassName", driverClassName)
                .withProperty("jdbc.url", "jdbc:mysql://localhost:3307/spring_project")
                .withProperty("jdbc.username", "local-user")
                .withProperty("jdbc.password", "local-password");
        XmlWebApplicationContext context = createContext(environment);
        try {
            context.refresh();
            HerokuDataSourceFactory dataSource = context.getBean("dataSource", HerokuDataSourceFactory.class);
            assertEquals("jdbc:mysql://localhost:3307/spring_project", dataSource.getUrl());
            assertEquals("local-user", dataSource.getUsername());
            assertEquals("local-password", dataSource.getPassword());
            assertEquals(MySQL57Dialect.class, context.getBean(jakarta.persistence.EntityManagerFactory.class)
                    .unwrap(SessionFactoryImplementor.class).getJdbcServices().getDialect().getClass());
        } finally {
            context.close();
        }
    }

    @Test
    public void pooledConnectionsAreReturnedAndPoolCanBeClosed() throws Exception {
        HerokuDataSourceFactory dataSource = new HerokuDataSourceFactory("", "org.hsqldb.jdbc.JDBCDriver",
                "jdbc:hsqldb:mem:pooltest", "sa", "");
        dataSource.setMaximumPoolSize(2);
        dataSource.setMinimumIdle(0);
        dataSource.init();
        try {
            try (java.sql.Connection first = dataSource.getConnection();
                    java.sql.Connection second = dataSource.getConnection()) {
                assertEquals(2, dataSource.getHikariPoolMXBean().getActiveConnections());
            }
            assertEquals(0, dataSource.getHikariPoolMXBean().getActiveConnections());
        } finally {
            dataSource.close();
        }
        assertTrue(dataSource.isClosed());
    }

    @Test
    public void missingDatabaseConfigurationFailsClearly() {
        XmlWebApplicationContext context = createContext(new MockEnvironment());
        try {
            context.refresh();
            fail("Expected missing database configuration to prevent startup");
        } catch (BeanCreationException exception) {
            assertTrue(exception.getMostSpecificCause().getMessage().contains("Set DATABASE_URL"));
        } finally {
            context.close();
        }
    }

    private XmlWebApplicationContext createContext(MockEnvironment environment) {
        XmlWebApplicationContext context = new XmlWebApplicationContext();
        context.setClassLoader(new ClassLoader(getClass().getClassLoader()) {
            @Override
            public URL getResource(String name) {
                return "prop.properties".equals(name) ? null : super.getResource(name);
            }
        });
        context.setEnvironment(environment);
        context.setServletContext(new MockServletContext(
                new File("src/main/webapp").getAbsolutePath(), new FileSystemResourceLoader()));
        context.setConfigLocation("/WEB-INF/root-context.xml");
        return context;
    }
}
