package com.saludxpert.db;

import com.saludxpert.config.AppConfig;

/**
 * Aplica las migraciones sin abrir la interfaz.
 * Uso: mvn compile exec:java@migrate
 */
public final class MigrateMain {

    private MigrateMain() {
    }

    public static void main(final String[] args) {
        final AppConfig config = AppConfig.load();
        System.out.println("Conectando con " + config.database());
        try (Database database = Database.open(config.database())) {
            database.migrate();
            System.out.println("Esquema al día.");
        }
    }
}
