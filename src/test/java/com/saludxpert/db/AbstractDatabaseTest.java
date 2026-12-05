package com.saludxpert.db;

import com.saludxpert.config.DatabaseConfig;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

/**
 * Base de las pruebas que usan una base de datos real. No usa Docker: necesita un
 * servidor MySQL o MariaDB local y estas variables de entorno:
 * <pre>
 *   SALUDXPERT_TEST_DB_URL       jdbc:mysql://localhost:3306/saludxpert_test
 *   SALUDXPERT_TEST_DB_USER
 *   SALUDXPERT_TEST_DB_PASSWORD
 * </pre>
 * Si no están definidas, las pruebas se omiten. Por seguridad, el nombre de la base
 * debe terminar en "_test" porque estas pruebas BORRAN todas sus tablas.
 */
public abstract class AbstractDatabaseTest {

    protected static Database database;
    protected static Jdbc jdbc;

    @BeforeAll
    static void connect() throws SQLException {
        final String url = System.getenv("SALUDXPERT_TEST_DB_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(),
                "SALUDXPERT_TEST_DB_URL no está definida: prueba omitida.");
        final String path = url.contains("?") ? url.substring(0, url.indexOf('?')) : url;
        final String name = path.substring(path.lastIndexOf('/') + 1);
        if (!name.endsWith("_test")) {
            throw new IllegalStateException("Por seguridad, la base de pruebas debe terminar en _test y es: " + name);
        }
        final String user = System.getenv().getOrDefault("SALUDXPERT_TEST_DB_USER", "root");
        final String password = System.getenv().getOrDefault("SALUDXPERT_TEST_DB_PASSWORD", "");
        database = Database.open(new DatabaseConfig(url, user, password, 3));
        jdbc = new Jdbc(database.dataSource());
        dropEverything();
    }

    @AfterAll
    static void disconnect() {
        if (database != null) {
            database.close();
            database = null;
            jdbc = null;
        }
    }

    protected static void dropEverything() throws SQLException {
        try (Connection c = database.dataSource().getConnection(); Statement s = c.createStatement()) {
            s.execute("SET FOREIGN_KEY_CHECKS = 0");
            final List<String> tables = new ArrayList<>();
            try (ResultSet rs = s.executeQuery("SHOW TABLES")) {
                while (rs.next()) {
                    tables.add(rs.getString(1));
                }
            }
            for (final String table : tables) {
                s.execute("DROP TABLE `" + table + "`");
            }
            s.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
    }

    @BeforeEach
    void freshSchema() throws SQLException {
        dropEverything();
        database.migrate();
    }
}
