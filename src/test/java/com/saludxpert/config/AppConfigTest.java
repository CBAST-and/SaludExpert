package com.saludxpert.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppConfigTest {

    @TempDir
    Path tmp;

    private Path writeFile(final String name, final String content) throws IOException {
        final Path file = tmp.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    @Test
    void defaultsComeFromTheBundledFile() {
        final DatabaseConfig db = AppConfig.load(Map.of(), List.of()).database();
        assertTrue(db.url().startsWith("jdbc:mysql://localhost:3306/saludxpert"));
        assertEquals("saludxpert", db.user());
        assertEquals("", db.password());
        assertEquals(5, db.poolSize());
    }

    @Test
    void fileOverridesDefaults() throws IOException {
        final Path file = writeFile("a.properties", "db.user=ana\ndb.password=clave-ñ\ndb.pool.size=8\n");
        final DatabaseConfig db = AppConfig.load(Map.of(), List.of(file)).database();
        assertEquals("ana", db.user());
        assertEquals("clave-ñ", db.password());
        assertEquals(8, db.poolSize());
    }

    @Test
    void laterFilesWinOverEarlierOnes() throws IOException {
        final Path first = writeFile("1.properties", "db.user=primero\n");
        final Path second = writeFile("2.properties", "db.user=segundo\n");
        assertEquals("segundo", AppConfig.load(Map.of(), List.of(first, second)).database().user());
    }

    @Test
    void environmentOverridesFiles() throws IOException {
        final Path file = writeFile("a.properties", "db.user=desde-archivo\n");
        final Map<String, String> env = Map.of("SALUDXPERT_DB_USER", "desde-entorno",
                "SALUDXPERT_DB_POOL_SIZE", "12");
        final DatabaseConfig db = AppConfig.load(env, List.of(file)).database();
        assertEquals("desde-entorno", db.user());
        assertEquals(12, db.poolSize());
    }

    @Test
    void missingFilesAreIgnored() {
        final Path missing = tmp.resolve("no-existe.properties");
        assertEquals("saludxpert", AppConfig.load(Map.of(), List.of(missing)).database().user());
    }

    @Test
    void passwordIsNeverPrintedByToString() {
        final DatabaseConfig db = new DatabaseConfig("jdbc:mysql://h/db", "u", "secreto123", 5);
        assertFalse(db.toString().contains("secreto123"));
        assertTrue(db.toString().contains("****"));
    }

    @Test
    void invalidPoolSizeIsRejected() {
        assertThrows(ConfigException.class, () -> new DatabaseConfig("jdbc:mysql://h/db", "u", "p", 0));
        assertThrows(ConfigException.class, () -> new DatabaseConfig("jdbc:mysql://h/db", "u", "p", 51));
        assertThrows(ConfigException.class,
                () -> AppConfig.load(Map.of("SALUDXPERT_DB_POOL_SIZE", "muchos"), List.of()));
    }

    @Test
    void blankOrMalformedUrlIsRejected() {
        assertThrows(ConfigException.class, () -> new DatabaseConfig(" ", "u", "p", 5));
        assertThrows(ConfigException.class, () -> new DatabaseConfig("mysql://h/db", "u", "p", 5));
    }

    @Test
    void blankUserIsRejected() {
        assertThrows(ConfigException.class, () -> new DatabaseConfig("jdbc:mysql://h/db", "", "p", 5));
    }
}
