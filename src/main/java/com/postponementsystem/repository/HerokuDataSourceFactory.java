package com.postponementsystem.repository;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import jakarta.annotation.PostConstruct;

import com.zaxxer.hikari.HikariDataSource;

public class HerokuDataSourceFactory extends HikariDataSource {

    private final String databaseUrl;
    private final String localDriver;
    private final String localUrl;
    private final String localUsername;
    private final String localPassword;

    public HerokuDataSourceFactory(String databaseUrl, String localDriver, String localUrl,
            String localUsername, String localPassword) {
        this.databaseUrl = databaseUrl;
        this.localDriver = localDriver;
        this.localUrl = localUrl;
        this.localUsername = localUsername;
        this.localPassword = localPassword;
    }

    @PostConstruct
    public void init() {
        if (databaseUrl != null && !databaseUrl.isEmpty()) {
            try {
                URI dbUri = new URI(databaseUrl);
                String userInfo = dbUri.getRawUserInfo();
                if (!("postgres".equals(dbUri.getScheme()) || "postgresql".equals(dbUri.getScheme()))
                        || dbUri.getHost() == null || dbUri.getRawPath() == null
                        || dbUri.getRawPath().length() < 2 || userInfo == null || userInfo.isEmpty()
                        || dbUri.getRawFragment() != null) {
                    throw new IllegalArgumentException("DATABASE_URL must be a PostgreSQL URL with a host, database and user");
                }
                int separator = userInfo.indexOf(':');
                String username = decodeUserInfo(separator < 0 ? userInfo : userInfo.substring(0, separator));
                String password = separator < 0 ? "" : decodeUserInfo(userInfo.substring(separator + 1));
                if (username.isEmpty()) {
                    throw new IllegalArgumentException("DATABASE_URL must include a PostgreSQL user");
                }
                String host = dbUri.getHost();
                String dbUrl = "jdbc:postgresql://" + host + (dbUri.getPort() < 0 ? "" : ":" + dbUri.getPort())
                        + dbUri.getRawPath()
                        + (dbUri.getRawQuery() == null ? "" : "?" + dbUri.getRawQuery());

                setDriverClassName("org.postgresql.Driver");
                setJdbcUrl(dbUrl);
                setUsername(username);
                setPassword(password);
            } catch (URISyntaxException e) {
                throw new IllegalArgumentException("DATABASE_URL is not a valid PostgreSQL URL");
            }
        } else {
            if (localDriver.isEmpty() || localUrl.isEmpty()) {
                throw new IllegalStateException(
                        "Set DATABASE_URL or provide jdbc.driverClassName and jdbc.url in prop.properties");
            }
            setDriverClassName(localDriver);
            setJdbcUrl(localUrl);
            setUsername(localUsername);
            setPassword(localPassword);
        }
    }

    public String getUrl() {
        return getJdbcUrl();
    }

    private static String decodeUserInfo(String value) {
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}


