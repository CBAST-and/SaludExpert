package com.saludxpert.db;

import com.saludxpert.config.DatabaseConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;

/**
 * Pool de conexiones de la aplicación. Reemplaza a la clase original
 * DatabaseConnection, que abría una conexión nueva por consulta y con
 * credenciales escritas en el código.
 */
public final class Database implements AutoCloseable {

    private static final long CONNECTION_TIMEOUT_MS = 5_000;
    private static final String POOL_NAME = "saludxpert";

    private final HikariDataSource dataSource;

    private Database(final HikariDataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Abre el pool y falla de inmediato si la base no responde.
     *
     * @throws DbException si no se puede conectar
     */
    public static Database open(final DatabaseConfig config) {
        final HikariConfig hikari = new HikariConfig();
        hikari.setPoolName(POOL_NAME);
        hikari.setJdbcUrl(config.url());
        hikari.setUsername(config.user());
        hikari.setPassword(config.password());
        hikari.setMaximumPoolSize(config.poolSize());
        hikari.setConnectionTimeout(CONNECTION_TIMEOUT_MS);
        try {
            return new Database(new HikariDataSource(hikari));
        } catch (RuntimeException e) {
            throw new DbException("No se pudo conectar a la base de datos (" + config.url()
                    + "). Revisa la configuración y que el servidor esté en marcha.", e);
        }
    }

    /** Aplica las migraciones pendientes. Es seguro llamarlo en cada arranque. */
    public void migrate() {
        try {
            Migrations.run(dataSource);
        } catch (RuntimeException e) {
            throw new DbException("Falló la actualización del esquema de la base de datos.", e);
        }
    }

    public DataSource dataSource() {
        return dataSource;
    }

    @Override
    public void close() {
        dataSource.close();
    }
}
