package com.saludxpert.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.config.DatabaseConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Prueba el esquema contra una base real. No usa Docker: necesita un servidor
 * MySQL o MariaDB local y estas variables de entorno:
 * <pre>
 *   SALUDXPERT_TEST_DB_URL       jdbc:mysql://localhost:3306/saludxpert_test
 *   SALUDXPERT_TEST_DB_USER
 *   SALUDXPERT_TEST_DB_PASSWORD
 * </pre>
 * Si no están definidas, la prueba se omite. Por seguridad, el nombre de la
 * base debe terminar en "_test" porque la prueba BORRA todas sus tablas.
 */
class DatabaseMigrationTest {

    private static Database database;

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
        database = Database.open(new DatabaseConfig(url, user, password, 2));
        dropEverything();
    }

    @AfterAll
    static void disconnect() {
        if (database != null) {
            database.close();
        }
    }

    private static void dropEverything() throws SQLException {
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

    private long count(final String table) throws SQLException {
        try (Connection c = database.dataSource().getConnection();
                Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private long insertUsuario(final String correo, final String rol) throws SQLException {
        try (Connection c = database.dataSource().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO usuarios (correo, password_hash, rol) VALUES (?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, correo);
            ps.setString(2, "$2a$12$hashDePruebaHashDePruebaHashDePruebaHashDePruebaHashDeP");
            ps.setString(3, rol);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private long insertPaciente(final String correo, final String cedula) throws SQLException {
        final long usuario = insertUsuario(correo, "PACIENTE");
        try (Connection c = database.dataSource().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO pacientes (usuario_id, nombre, apellido, cedula, telefono, genero, fecha_nacimiento) "
                                + "VALUES (?, 'Ana', 'Pérez', ?, '8090000000', 'FEMENINO', '1990-05-17')",
                        Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, usuario);
            ps.setString(2, cedula);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private long insertDoctor(final String correo, final String cedula) throws SQLException {
        final long usuario = insertUsuario(correo, "DOCTOR");
        try (Connection c = database.dataSource().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO doctores (usuario_id, nombre, apellidos, cedula, telefono, genero, especialidad_id) "
                                + "VALUES (?, 'Luis', 'Gómez', ?, '8091111111', 'MASCULINO', "
                                + "(SELECT id FROM especialidades WHERE nombre = 'Cardiología'))",
                        Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, usuario);
            ps.setString(2, cedula);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private long insertCita(final long paciente, final long doctor, final String hora) throws SQLException {
        try (Connection c = database.dataSource().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO citas (paciente_id, doctor_id, fecha, hora, motivo) VALUES (?, ?, '2027-01-15', ?, 'Control')",
                        Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, paciente);
            ps.setLong(2, doctor);
            ps.setString(3, hora);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private void cancelCita(final long id) throws SQLException {
        try (Connection c = database.dataSource().getConnection();
                PreparedStatement ps = c.prepareStatement("UPDATE citas SET estado = 'CANCELADA' WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    @Test
    void migrationCreatesTablesAndSeedsSpecialties() throws SQLException {
        assertEquals(10, count("especialidades"));
        assertEquals(0, count("usuarios"));
        assertEquals(0, count("citas"));
    }

    @Test
    void runningMigrationsTwiceChangesNothing() throws SQLException {
        database.migrate();
        assertEquals(10, count("especialidades"));
    }

    @Test
    void emailIsUniqueIgnoringCase() throws SQLException {
        insertUsuario("Ana@Correo.com", "PACIENTE");
        assertThrows(SQLException.class, () -> insertUsuario("ana@correo.com", "PACIENTE"));
    }

    @Test
    void cedulaIsUniqueAmongPatients() throws SQLException {
        insertPaciente("a@x.com", "00100000001");
        assertThrows(SQLException.class, () -> insertPaciente("b@x.com", "00100000001"));
    }

    @Test
    void sameDoctorCannotBeBookedTwiceInTheSameSlot() throws SQLException {
        final long doctor = insertDoctor("d@doctor.saludxpert.com", "00200000001");
        final long p1 = insertPaciente("p1@x.com", "00100000001");
        final long p2 = insertPaciente("p2@x.com", "00100000002");
        insertCita(p1, doctor, "10:00:00");
        assertThrows(SQLException.class, () -> insertCita(p2, doctor, "10:00:00"));
        assertEquals(1, count("citas"));
    }

    @Test
    void samePatientCannotHaveTwoAppointmentsAtTheSameTime() throws SQLException {
        final long d1 = insertDoctor("d1@doctor.saludxpert.com", "00200000001");
        final long d2 = insertDoctor("d2@doctor.saludxpert.com", "00200000002");
        final long p = insertPaciente("p@x.com", "00100000001");
        insertCita(p, d1, "10:00:00");
        assertThrows(SQLException.class, () -> insertCita(p, d2, "10:00:00"));
    }

    @Test
    void aCancelledSlotCanBeBookedAgain() throws SQLException {
        final long doctor = insertDoctor("d@doctor.saludxpert.com", "00200000001");
        final long p1 = insertPaciente("p1@x.com", "00100000001");
        final long p2 = insertPaciente("p2@x.com", "00100000002");
        final long first = insertCita(p1, doctor, "10:00:00");
        cancelCita(first);
        insertCita(p2, doctor, "10:00:00");
        assertEquals(2, count("citas"));
    }

    @Test
    void differentSlotsForTheSameDoctorAreAllowed() throws SQLException {
        final long doctor = insertDoctor("d@doctor.saludxpert.com", "00200000001");
        final long p = insertPaciente("p@x.com", "00100000001");
        insertCita(p, doctor, "10:00:00");
        insertCita(p, doctor, "10:30:00");
        assertTrue(count("citas") == 2);
    }

    @Test
    void invalidBloodTypeIsRejected() throws SQLException {
        final long usuario = insertUsuario("p@x.com", "PACIENTE");
        try (Connection c = database.dataSource().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO pacientes (usuario_id, nombre, apellido, cedula, telefono, genero, fecha_nacimiento, tipo_sangre) "
                                + "VALUES (?, 'A', 'B', '1', '1', 'FEMENINO', '1990-01-01', 'Z+')")) {
            ps.setLong(1, usuario);
            assertThrows(SQLException.class, ps::executeUpdate);
        }
    }
}
