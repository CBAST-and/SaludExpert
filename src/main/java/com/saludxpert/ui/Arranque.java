package com.saludxpert.ui;

import com.saludxpert.config.AppConfig;
import com.saludxpert.db.Database;
import java.time.Clock;

/** Startup sequence of the application: configuration, database, migrations and services. */
public final class Arranque {

    /** Reports progress to the loading screen. */
    @FunctionalInterface
    public interface Progreso {
        /**
         * @param fraccion progress between 0 and 1
         * @param mensaje  user-facing status message
         */
        void avanzar(double fraccion, String mensaje);
    }

    /**
     * Result of a successful startup.
     *
     * @param servicios                  ready-to-use services (they own the open database)
     * @param necesitaConfiguracionInicial whether the first administrator must still be created
     */
    public record Estado(Servicios servicios, boolean necesitaConfiguracionInicial) {
    }

    private Arranque() {
    }

    /**
     * Opens configuration and database, applies migrations and builds the
     * services. It is meant to run on a background thread. If anything fails
     * after opening the database, the pool is closed before propagating.
     *
     * @param progreso progress callback for the loading screen
     * @return the ready services
     * @throws com.saludxpert.config.ConfigException if the configuration is invalid
     * @throws com.saludxpert.db.DbException if the database cannot be reached or migrated
     */
    public static Estado ejecutar(final Progreso progreso) {
        progreso.avanzar(0.10, "Leyendo la configuración…");
        final AppConfig config = AppConfig.load();

        progreso.avanzar(0.35, "Conectando con la base de datos…");
        final Database database = Database.open(config.database());
        try {
            progreso.avanzar(0.65, "Actualizando la base de datos…");
            database.migrate();

            progreso.avanzar(0.90, "Preparando el sistema…");
            final Servicios servicios = new Servicios(database, Clock.systemUTC());
            final boolean primerArranque = servicios.primerArranque.necesitaConfiguracionInicial();

            progreso.avanzar(1.0, "Listo");
            return new Estado(servicios, primerArranque);
        } catch (RuntimeException e) {
            database.close();
            throw e;
        }
    }
}
