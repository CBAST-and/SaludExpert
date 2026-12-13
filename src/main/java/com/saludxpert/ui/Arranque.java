package com.saludxpert.ui;

import com.saludxpert.config.AppConfig;
import com.saludxpert.db.Database;
import java.time.Clock;

/** Secuencia de arranque de la aplicación: configuración, base de datos, migraciones y servicios. */
public final class Arranque {

    /** Avisa del avance a la pantalla de carga. */
    @FunctionalInterface
    public interface Progreso {
        void avanzar(double fraccion, String mensaje);
    }

    /** Resultado del arranque: los servicios listos y si todavía hay que crear el primer administrador. */
    public record Estado(Servicios servicios, boolean necesitaConfiguracionInicial) {
    }

    private Arranque() {
    }

    /**
     * Se ejecuta en un hilo de fondo.
     *
     * @throws com.saludxpert.config.ConfigException si la configuración es inválida
     * @throws com.saludxpert.db.DbException si no se puede conectar o actualizar la base de datos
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
