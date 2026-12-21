package com.saludxpert.db;

import com.saludxpert.config.DatabaseConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;

/**
 * Application connection pool. Replaces v1's DatabaseConnection, which opened a
 * new connection per query and had credentials written in code.
 */
public final class Database implements AutoCloseable {

    private static final long CONNECTION_TIMEOUT_MS = 5_000;
    private static final String POOL_NAME = "saludxpert";

    private final HikariDataSource dataSource;

    private Database(final HikariDataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Opens the pool and fails immediately if the database does not answer.
     *
     * @param config connection settings
     * @return the open pool
     * @throws DbException if it cannot connect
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

    /**
     * Applies pending migrations. Safe to call on every startup.
     *
     * @throws DbException if the migration fails
     */
    public void migrate() {
        try {
            Migrations.run(dataSource);
        } catch (RuntimeException e) {
            throw new DbException("Falló la actualización del esquema de la base de datos.", e);
        }
    }

    /** @return the pool as a {@link DataSource} */
    public DataSource dataSource() {
        return dataSource;
    }

    @Override
    public void close() {
        dataSource.close();
    }
}
