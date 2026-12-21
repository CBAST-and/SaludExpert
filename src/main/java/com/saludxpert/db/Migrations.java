package com.saludxpert.db;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;

/**
 * Applies the migrations from src/main/resources/db/migration.
 * It is the only class that knows Flyway; the rest of the application does not
 * depend on it.
 */
final class Migrations {

    private static final String LOCATION = "classpath:db/migration";

    private Migrations() {
    }

    /**
     * Runs all pending migrations against the data source.
     *
     * @param dataSource connection source
     */
    static void run(final DataSource dataSource) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations(LOCATION)
                .load()
                .migrate();
    }
}
