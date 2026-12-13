package org.flywaydb.core;

import java.nio.file.*;
import java.sql.*;
import java.util.*;
import javax.sql.DataSource;

/** SUSTITUTO SOLO PARA PRUEBAS LOCALES: ejecuta db/migration/V*.sql en orden. No es Flyway. */
public class Flyway {
    public static class Config {
        DataSource ds;
        public Config dataSource(DataSource d) { ds = d; return this; }
        public Config locations(String... l) { return this; }
        public Flyway load() { return new Flyway(ds); }
    }
    public static Config configure() { return new Config(); }
    private final DataSource ds;
    private Flyway(DataSource ds) { this.ds = ds; }
    public void migrate() {
        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS stub_history (version INT PRIMARY KEY)");
            List<Path> files = new ArrayList<>();
            try (DirectoryStream<Path> d = Files.newDirectoryStream(Path.of(System.getProperty("stub.dir")), "V*.sql")) { d.forEach(files::add); }
            files.sort(Comparator.comparingInt(p -> Integer.parseInt(p.getFileName().toString().substring(1, p.getFileName().toString().indexOf("__")))));
            for (Path f : files) {
                int v = Integer.parseInt(f.getFileName().toString().substring(1, f.getFileName().toString().indexOf("__")));
                try (ResultSet rs = s.executeQuery("SELECT 1 FROM stub_history WHERE version = " + v)) { if (rs.next()) continue; }
                StringBuilder sb = new StringBuilder();
                for (String line : Files.readAllLines(f)) if (!line.trim().startsWith("--")) sb.append(line).append('\n');
                for (String stmt : sb.toString().split(";\\s*\n")) if (!stmt.isBlank()) s.execute(stmt);
                s.execute("INSERT INTO stub_history VALUES (" + v + ")");
            }
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}
