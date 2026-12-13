package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Citas. Reemplaza a CitasDAO: pacientes y doctores se identifican por id (no por
 * nombre) y la base de datos impide reservar dos veces una franja activa.
 */
public final class CitaRepositorio {

    private static final String SELECT = "SELECT id, paciente_id, doctor_id, fecha, hora, motivo, estado, "
            + "motivo_cancelacion, creada_en FROM citas";

    private static final String SELECT_DETALLE = "SELECT c.id, c.paciente_id, c.doctor_id, c.fecha, c.hora, "
            + "c.motivo, c.estado, c.motivo_cancelacion, c.creada_en, "
            + "CONCAT(p.nombre, ' ', p.apellido) AS paciente_nombre, "
            + "CONCAT(d.nombre, ' ', d.apellidos) AS doctor_nombre, e.nombre AS especialidad "
            + "FROM citas c JOIN pacientes p ON p.id = c.paciente_id JOIN doctores d ON d.id = c.doctor_id "
            + "JOIN especialidades e ON e.id = d.especialidad_id";

    private static Cita leerCita(final java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Cita(
                rs.getLong("id"),
                rs.getLong("paciente_id"),
                rs.getLong("doctor_id"),
                rs.getObject("fecha", LocalDate.class),
                rs.getObject("hora", LocalTime.class),
                rs.getString("motivo"),
                EstadoCita.valueOf(rs.getString("estado")),
                rs.getString("motivo_cancelacion"),
                rs.getObject("creada_en", LocalDateTime.class));
    }

    private static final RowMapper<Cita> MAPPER = CitaRepositorio::leerCita;

    private static final RowMapper<CitaDetalle> DETALLE_MAPPER = rs -> new CitaDetalle(
            leerCita(rs), rs.getString("paciente_nombre"), rs.getString("doctor_nombre"), rs.getString("especialidad"));

    private final Jdbc jdbc;

    public CitaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Cita> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    /**
     * Reserva la cita. El estado inicial es PENDIENTE.
     *
     * @throws com.saludxpert.db.ClaveDuplicadaException si el doctor o el paciente ya tienen una cita
     *         activa en esa fecha y hora
     */
    public Cita insertar(final NuevaCita nueva) {
        final long id = jdbc.insert("INSERT INTO citas (paciente_id, doctor_id, fecha, hora, motivo) "
                + "VALUES (?, ?, ?, ?, ?)", ps -> {
                    ps.setLong(1, nueva.pacienteId());
                    ps.setLong(2, nueva.doctorId());
                    ps.setObject(3, nueva.fecha());
                    ps.setObject(4, nueva.hora());
                    ps.setString(5, nueva.motivo());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("La cita recién creada no se encuentra."));
    }

    /** Citas de un paciente, de la más reciente a la más antigua. */
    public List<CitaDetalle> listarPorPaciente(final long pacienteId) {
        return jdbc.query(SELECT_DETALLE + " WHERE c.paciente_id = ? ORDER BY c.fecha DESC, c.hora DESC",
                ps -> ps.setLong(1, pacienteId), DETALLE_MAPPER);
    }

    /** Agenda de un doctor un día concreto. */
    public List<CitaDetalle> listarPorDoctorYFecha(final long doctorId, final LocalDate fecha) {
        return jdbc.query(SELECT_DETALLE + " WHERE c.doctor_id = ? AND c.fecha = ? ORDER BY c.hora",
                ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, fecha);
                }, DETALLE_MAPPER);
    }

    /** Todas las citas de un día (vista de recepción). */
    public List<CitaDetalle> listarPorFecha(final LocalDate fecha) {
        return jdbc.query(SELECT_DETALLE + " WHERE c.fecha = ? ORDER BY c.hora, doctor_nombre",
                ps -> ps.setObject(1, fecha), DETALLE_MAPPER);
    }

    /** ¿El doctor ya tiene una cita activa (no cancelada) en esa franja? */
    public boolean franjaOcupada(final long doctorId, final LocalDate fecha, final LocalTime hora) {
        return !jdbc.query("SELECT 1 FROM citas WHERE doctor_id = ? AND fecha = ? AND hora = ? "
                + "AND estado <> 'CANCELADA'", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, fecha);
                    ps.setObject(3, hora);
                }, rs -> 1).isEmpty();
    }

    /** ¿El paciente ya tiene otra cita activa a esa hora? {@code excluirCitaId} permite ignorar la cita que se está moviendo (0 si no hay). */
    public boolean franjaOcupadaPorPaciente(final long pacienteId, final LocalDate fecha, final LocalTime hora,
            final long excluirCitaId) {
        return !jdbc.query("SELECT 1 FROM citas WHERE paciente_id = ? AND fecha = ? AND hora = ? "
                + "AND estado <> 'CANCELADA' AND id <> ?", ps -> {
                    ps.setLong(1, pacienteId);
                    ps.setObject(2, fecha);
                    ps.setObject(3, hora);
                    ps.setLong(4, excluirCitaId);
                }, rs -> 1).isEmpty();
    }

    /** Citas pendientes de un paciente desde una fecha (inclusive). */
    public long contarPendientesDePaciente(final long pacienteId, final LocalDate desde) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM citas WHERE paciente_id = ? AND estado = 'PENDIENTE' "
                + "AND fecha >= ?", ps -> {
                    ps.setLong(1, pacienteId);
                    ps.setObject(2, desde);
                }, rs -> rs.getLong("n")).orElse(0L);
    }

    /** Citas pendientes o en curso de un doctor desde una fecha (inclusive). */
    public long contarActivasDeDoctorDesde(final long doctorId, final LocalDate desde) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM citas WHERE doctor_id = ? AND estado IN ('PENDIENTE', 'EN_CURSO') "
                + "AND fecha >= ?", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, desde);
                }, rs -> rs.getLong("n")).orElse(0L);
    }

    /** Citas pendientes o en curso desde una fecha (inclusive), de todo el centro. */
    public long contarActivasDesde(final LocalDate desde) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM citas WHERE estado IN ('PENDIENTE', 'EN_CURSO') AND fecha >= ?",
                ps -> ps.setObject(1, desde), rs -> rs.getLong("n")).orElse(0L);
    }

    /**
     * Cambia el estado solo si la cita sigue en el estado esperado. Así, si otra persona la cambió
     * mientras tanto (por ejemplo, el doctor la inició mientras el paciente la cancelaba), no se pisa.
     *
     * @return true si se cambió
     */
    public boolean cambiarEstado(final long id, final EstadoCita desde, final EstadoCita hasta,
            final String motivoCancelacion) {
        final String motivo = hasta == EstadoCita.CANCELADA && motivoCancelacion != null
                && !motivoCancelacion.isBlank() ? motivoCancelacion.trim() : null;
        return jdbc.update("UPDATE citas SET estado = ?, motivo_cancelacion = ? WHERE id = ? AND estado = ?", ps -> {
            ps.setString(1, hasta.name());
            Params.setString(ps, 2, motivo);
            ps.setLong(3, id);
            ps.setString(4, desde.name());
        }) > 0;
    }

    /**
     * ¿El doctor tiene alguna cita no cancelada con ese paciente? Es la condición para
     * que el doctor pueda ver la ficha clínica del paciente.
     */
    public boolean existeCitaEntre(final long doctorId, final long pacienteId) {
        return !jdbc.query("SELECT 1 FROM citas WHERE doctor_id = ? AND paciente_id = ? AND estado <> 'CANCELADA' "
                + "LIMIT 1", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setLong(2, pacienteId);
                }, rs -> 1).isEmpty();
    }

    /** Horas con cita activa de un doctor ese día; sirve para ocultar franjas no disponibles. */
    public List<LocalTime> horasOcupadas(final long doctorId, final LocalDate fecha) {
        return jdbc.query("SELECT hora FROM citas WHERE doctor_id = ? AND fecha = ? AND estado <> 'CANCELADA' "
                + "ORDER BY hora", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, fecha);
                }, rs -> rs.getObject("hora", LocalTime.class));
    }

    /**
     * Cambia el estado. El motivo solo se guarda al cancelar. Las reglas de qué cambios
     * están permitidos las aplica el servicio de citas (Etapa 5).
     *
     * @return true si la cita existe
     */
    public boolean actualizarEstado(final long id, final EstadoCita nuevoEstado, final String motivoCancelacion) {
        final String motivo = nuevoEstado == EstadoCita.CANCELADA && motivoCancelacion != null
                && !motivoCancelacion.isBlank() ? motivoCancelacion.trim() : null;
        return jdbc.update("UPDATE citas SET estado = ?, motivo_cancelacion = ? WHERE id = ?", ps -> {
            ps.setString(1, nuevoEstado.name());
            Params.setString(ps, 2, motivo);
            ps.setLong(3, id);
        }) > 0;
    }

    /**
     * Mueve una cita pendiente a otra fecha y hora.
     *
     * @return true si se movió; false si la cita no existe o ya no está pendiente
     * @throws com.saludxpert.db.ClaveDuplicadaException si la nueva franja está ocupada
     */
    public boolean reprogramar(final long id, final LocalDate fecha, final LocalTime hora) {
        return jdbc.update("UPDATE citas SET fecha = ?, hora = ? WHERE id = ? AND estado = 'PENDIENTE'", ps -> {
            ps.setObject(1, fecha);
            ps.setObject(2, hora);
            ps.setLong(3, id);
        }) > 0;
    }
}
