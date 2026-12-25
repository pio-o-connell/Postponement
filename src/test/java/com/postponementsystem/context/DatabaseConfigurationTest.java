package com.postponementsystem.context;

import java.io.File;
import java.net.URL;

import org.junit.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.core.io.FileSystemResourceLoader;
import com.postponementsystem.repository.HerokuDataSourceFactory;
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
