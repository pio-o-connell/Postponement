package com.postponementsystem.repository;

import org.hibernate.community.dialect.MySQLLegacyDialect;
import org.hibernate.dialect.DatabaseVersion;

public class MySQL57Dialect extends MySQLLegacyDialect {
	public MySQL57Dialect() {
		super(DatabaseVersion.make(5, 7));
	}
}
