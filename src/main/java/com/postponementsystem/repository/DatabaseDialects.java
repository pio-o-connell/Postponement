package com.postponementsystem.repository;

/** Chooses the Hibernate dialect for the supported databases from the JDBC URL. */
public final class DatabaseDialects {

	public static final String POSTGRESQL = "org.hibernate.dialect.PostgreSQLDialect";
	public static final String MYSQL = "com.postponementsystem.repository.MySQL57Dialect";
	public static final String HSQL = "org.hibernate.dialect.HSQLDialect";

	private DatabaseDialects() {
	}

	/** PostgreSQL for jdbc:postgresql URLs (including DATABASE_URL), HSQLDB for tests, MySQL otherwise. */
	public static String forUrl(String jdbcUrl) {
		String url = jdbcUrl == null ? "" : jdbcUrl.toLowerCase();
		if (url.startsWith("jdbc:postgresql:")) {
			return POSTGRESQL;
		}
		if (url.startsWith("jdbc:hsqldb:")) {
			return HSQL;
		}
		return MYSQL;
	}
}
