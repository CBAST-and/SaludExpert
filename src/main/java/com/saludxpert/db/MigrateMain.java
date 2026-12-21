package com.saludxpert.db;

import com.saludxpert.config.AppConfig;

/**
 * Applies the migrations without opening the interface.
 * Usage: {@code mvn compile exec:java@migrate} (requires a reachable database).
 */
public final class MigrateMain {

    private MigrateMain() {
    }

    /**
     * @param args ignored
     */
    public static void main(final String[] args) {
        final AppConfig config = AppConfig.load();
        System.out.println("Conectando con " + config.database());
        try (Database database = Database.open(config.database())) {
            database.migrate();
            System.out.println("Esquema al día.");
        }
    }
}
