package com.saludxpert.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Application configuration. It is assembled in layers; the last one that
 * defines a value wins:
 * <ol>
 *   <li>packaged application.properties (defaults, no secrets)</li>
 *   <li>~/.saludxpert/application.properties</li>
 *   <li>config/application.local.properties (working directory)</li>
 *   <li>the file named by the SALUDXPERT_CONFIG variable</li>
 *   <li>SALUDXPERT_DB_* environment variables</li>
 * </ol>
 *
 * @param database connection settings resolved from all layers
 */
public record AppConfig(DatabaseConfig database) {

    private static final String CLASSPATH_DEFAULTS = "/application.properties";
    private static final String ENV_CONFIG_FILE = "SALUDXPERT_CONFIG";

    private static final Map<String, String> ENV_TO_PROPERTY = Map.of(
            "SALUDXPERT_DB_URL", "db.url",
            "SALUDXPERT_DB_USER", "db.user",
            "SALUDXPERT_DB_PASSWORD", "db.password",
            "SALUDXPERT_DB_POOL_SIZE", "db.pool.size");

    /**
     * Loads the real configuration of the current environment.
     *
     * @return the merged configuration
     * @throws ConfigException if a configuration file cannot be read or a value is invalid
     */
    public static AppConfig load() {
        final Map<String, String> env = System.getenv();
        final List<Path> files = new ArrayList<>();
        files.add(Path.of(System.getProperty("user.home"), ".saludxpert", "application.properties"));
        files.add(Path.of("config", "application.local.properties"));
        final String custom = env.get(ENV_CONFIG_FILE);
        if (custom != null && !custom.isBlank()) {
            files.add(Path.of(custom));
        }
        return load(env, files);
    }

    /**
     * Variant with explicit inputs, intended for tests.
     *
     * @param env   environment variables to consider
     * @param files configuration files, in increasing priority order (missing ones are ignored)
     * @return the merged configuration
     */
    static AppConfig load(final Map<String, String> env, final List<Path> files) {
        final Properties merged = new Properties();
        readClasspathDefaults(merged);
        for (final Path file : files) {
            if (Files.isRegularFile(file)) {
                readFile(merged, file);
            }
        }
        for (final Map.Entry<String, String> mapping : ENV_TO_PROPERTY.entrySet()) {
            final String value = env.get(mapping.getKey());
            if (value != null && !value.isEmpty()) {
                merged.setProperty(mapping.getValue(), value);
            }
        }
        return new AppConfig(DatabaseConfig.from(merged));
    }

    private static void readClasspathDefaults(final Properties target) {
        try (InputStream in = AppConfig.class.getResourceAsStream(CLASSPATH_DEFAULTS)) {
            if (in == null) {
                throw new ConfigException("No se encontró " + CLASSPATH_DEFAULTS + " dentro de la aplicación.");
            }
            target.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new ConfigException("No se pudo leer la configuración por defecto.", e);
        }
    }

    private static void readFile(final Properties target, final Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            target.load(reader);
        } catch (IOException e) {
            throw new ConfigException("No se pudo leer el archivo de configuración: " + file, e);
        }
    }
}
