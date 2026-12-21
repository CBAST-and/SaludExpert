package com.saludxpert.config;

import java.util.Properties;

/**
 * Database connection settings. The password never appears in
 * {@link #toString()} so it cannot leak into logs.
 *
 * @param url      JDBC URL (must start with "jdbc:")
 * @param user     database user (required)
 * @param password database password (empty string if not set)
 * @param poolSize connection pool size (1-50)
 */
public record DatabaseConfig(String url, String user, String password, int poolSize) {

    private static final int MIN_POOL_SIZE = 1;
    private static final int MAX_POOL_SIZE = 50;

    public DatabaseConfig {
        if (url == null || url.isBlank()) {
            throw new ConfigException("Falta la configuración db.url (URL JDBC de la base de datos).");
        }
        if (!url.startsWith("jdbc:")) {
            throw new ConfigException("db.url debe empezar por \"jdbc:\" pero vale: " + url);
        }
        if (user == null || user.isBlank()) {
            throw new ConfigException("Falta la configuración db.user (usuario de la base de datos).");
        }
        if (password == null) {
            password = "";
        }
        if (poolSize < MIN_POOL_SIZE || poolSize > MAX_POOL_SIZE) {
            throw new ConfigException("db.pool.size debe estar entre " + MIN_POOL_SIZE
                    + " y " + MAX_POOL_SIZE + " pero vale: " + poolSize);
        }
    }

    /**
     * Builds the settings from already-merged properties.
     *
     * @param properties merged configuration (db.url, db.user, db.password, db.pool.size)
     * @return the validated settings
     * @throws ConfigException if a value is missing or invalid
     */
    public static DatabaseConfig from(final Properties properties) {
        final String rawPool = properties.getProperty("db.pool.size", "5").trim();
        final int pool;
        try {
            pool = Integer.parseInt(rawPool);
        } catch (NumberFormatException e) {
            throw new ConfigException("db.pool.size debe ser un número entero pero vale: " + rawPool, e);
        }
        return new DatabaseConfig(
                properties.getProperty("db.url"),
                properties.getProperty("db.user"),
                properties.getProperty("db.password"),
                pool);
    }

    /** @return a representation that never prints the password */
    @Override
    public String toString() {
        return "DatabaseConfig[url=" + url + ", user=" + user + ", password=****, poolSize=" + poolSize + "]";
    }
}
