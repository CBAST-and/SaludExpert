package com.saludxpert.db;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;

/**
 * Aplica las migraciones de src/main/resources/db/migration.
 * Es la única clase que conoce Flyway; el resto de la aplicación no depende de él.
 */
final class Migrations {

    private static final String LOCATION = "classpath:db/migration";

    private Migrations() {
    }

    static void run(final DataSource dataSource) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations(LOCATION)
                .load()
                .migrate();
    }
}
