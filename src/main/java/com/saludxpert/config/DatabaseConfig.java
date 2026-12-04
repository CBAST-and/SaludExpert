package com.saludxpert.config;

import java.util.Properties;

/**
 * Parámetros de conexión a la base de datos.
 * La contraseña nunca aparece en {@link #toString()} para que no llegue a los logs.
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

    /** Construye la configuración a partir de propiedades ya combinadas. */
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

    @Override
    public String toString() {
        return "DatabaseConfig[url=" + url + ", user=" + user + ", password=****, poolSize=" + poolSize + "]";
    }
}
