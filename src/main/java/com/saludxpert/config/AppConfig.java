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
 * Configuración de la aplicación. Se arma por capas; la última que defina un
 * valor gana:
 * <ol>
 *   <li>application.properties empaquetado (valores por defecto, sin secretos)</li>
 *   <li>~/.saludxpert/application.properties</li>
 *   <li>config/application.local.properties (carpeta de trabajo)</li>
 *   <li>el archivo indicado en la variable SALUDXPERT_CONFIG</li>
 *   <li>variables de entorno SALUDXPERT_DB_*</li>
 * </ol>
 */
public record AppConfig(DatabaseConfig database) {

    private static final String CLASSPATH_DEFAULTS = "/application.properties";
    private static final String ENV_CONFIG_FILE = "SALUDXPERT_CONFIG";

    private static final Map<String, String> ENV_TO_PROPERTY = Map.of(
            "SALUDXPERT_DB_URL", "db.url",
            "SALUDXPERT_DB_USER", "db.user",
            "SALUDXPERT_DB_PASSWORD", "db.password",
            "SALUDXPERT_DB_POOL_SIZE", "db.pool.size");

    /** Carga la configuración real del entorno actual. */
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

    /** Variante con entradas explícitas, pensada para pruebas. */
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
