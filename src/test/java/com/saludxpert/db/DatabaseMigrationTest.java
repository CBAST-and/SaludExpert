package com.saludxpert.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

/** Prueba el esquema (migraciones V1 a V3) contra una base real. Ver {@link AbstractDatabaseTest}. */
class DatabaseMigrationTest extends AbstractDatabaseTest {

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
            ps.setString(2, "$argon2id$v=19$m=65536,t=3,p=1$aaaaaaaaaaaaaaaaaaaaaa$aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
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
                                + "VALUES (?, 'A', 'B', '00100000009', '8090000000', 'FEMENINO', '1990-01-01', 'Z+')")) {
            ps.setLong(1, usuario);
            assertThrows(SQLException.class, ps::executeUpdate);
        }
    }

    private void insertarPacienteCon(final String cedula, final String telefono, final String pesoLb) throws SQLException {
        final long usuario = insertUsuario(cedula + "@x.com", "PACIENTE");
        try (Connection c = database.dataSource().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO pacientes (usuario_id, nombre, apellido, cedula, telefono, genero, fecha_nacimiento, peso_lb) "
                                + "VALUES (?, 'A', 'B', ?, ?, 'FEMENINO', '1990-01-01', ?)")) {
            ps.setLong(1, usuario);
            ps.setString(2, cedula);
            ps.setString(3, telefono);
            if (pesoLb == null) {
                ps.setNull(4, java.sql.Types.DECIMAL);
            } else {
                ps.setBigDecimal(4, new java.math.BigDecimal(pesoLb));
            }
            ps.executeUpdate();
        }
    }

    @Test
    void weightIsStoredInPoundsAndRangeChecked() throws SQLException {
        insertarPacienteCon("00100000011", "8090000000", "150.50");
        insertarPacienteCon("00100000012", "8090000000", null);
        assertThrows(SQLException.class, () -> insertarPacienteCon("00100000013", "8090000000", "0"));
        assertThrows(SQLException.class, () -> insertarPacienteCon("00100000014", "8090000000", "701"));
        assertEquals(2, count("pacientes"));
    }

    @Test
    void cedulaAndPhoneFormatsAreEnforcedByTheDatabase() throws SQLException {
        assertThrows(SQLException.class, () -> insertarPacienteCon("123", "8090000000", null));
        assertThrows(SQLException.class, () -> insertarPacienteCon("0010000002A", "8090000000", null));
        assertThrows(SQLException.class, () -> insertarPacienteCon("00100000021", "12345", null));
        assertEquals(0, count("pacientes"));
    }
}
