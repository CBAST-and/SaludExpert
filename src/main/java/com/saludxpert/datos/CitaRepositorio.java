package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Appointments ({@code citas}). Replaces v1's CitasDAO: patients and doctors are
 * referenced by id (not name) and the database itself prevents booking an active
 * slot twice (generated column {@code slot_ocupado}).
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
                rs.getObject("creada_en", java.time.LocalDateTime.class));
    }

    private static final RowMapper<Cita> MAPPER = CitaRepositorio::leerCita;

    private static final RowMapper<CitaDetalle> DETALLE_MAPPER = rs -> new CitaDetalle(
            leerCita(rs), rs.getString("paciente_nombre"), rs.getString("doctor_nombre"), rs.getString("especialidad"));

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public CitaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param id appointment id
     * @return the appointment, or empty if it does not exist
     */
    public Optional<Cita> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    /**
     * Books the appointment. The initial state is PENDIENTE.
     *
     * @param nueva validated booking data
     * @return the stored appointment with its generated id
     * @throws com.saludxpert.db.ClaveDuplicadaException if the doctor or the patient
     *         already has an active appointment at that date and time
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

    /**
     * @param pacienteId patient id
     * @return that patient's appointments, newest first
     */
    public List<CitaDetalle> listarPorPaciente(final long pacienteId) {
        return jdbc.query(SELECT_DETALLE + " WHERE c.paciente_id = ? ORDER BY c.fecha DESC, c.hora DESC",
                ps -> ps.setLong(1, pacienteId), DETALLE_MAPPER);
    }

    /**
     * @param doctorId doctor id
     * @param fecha    day
     * @return that doctor's appointments that day, by hour
     */
    public List<CitaDetalle> listarPorDoctorYFecha(final long doctorId, final LocalDate fecha) {
        return jdbc.query(SELECT_DETALLE + " WHERE c.doctor_id = ? AND c.fecha = ? ORDER BY c.hora",
                ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, fecha);
                }, DETALLE_MAPPER);
    }

    /**
     * @param fecha day
     * @return all appointments of that day (reception view), by hour and doctor
     */
    public List<CitaDetalle> listarPorFecha(final LocalDate fecha) {
        return jdbc.query(SELECT_DETALLE + " WHERE c.fecha = ? ORDER BY c.hora, doctor_nombre",
                ps -> ps.setObject(1, fecha), DETALLE_MAPPER);
    }

    /**
     * Whether the doctor already has an active (non-cancelled) appointment in
     * that slot.
     *
     * @param doctorId doctor id
     * @param fecha    day
     * @param hora     slot start
     * @return true if taken
     */
    public boolean franjaOcupada(final long doctorId, final LocalDate fecha, final LocalTime hora) {
        return !jdbc.query("SELECT 1 FROM citas WHERE doctor_id = ? AND fecha = ? AND hora = ? "
                + "AND estado <> 'CANCELADA'", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, fecha);
                    ps.setObject(3, hora);
                }, rs -> 1).isEmpty();
    }

    /**
     * Whether the patient already has another active appointment at that time.
     *
     * @param pacienteId    patient id
     * @param fecha         day
     * @param hora          slot start
     * @param excluirCitaId appointment to ignore (the one being moved), or 0
     * @return true if taken
     */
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

    /**
     * @param pacienteId patient id
     * @param desde      first day (inclusive)
     * @return pending appointments of that patient from that day on
     */
    public long contarPendientesDePaciente(final long pacienteId, final LocalDate desde) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM citas WHERE paciente_id = ? AND estado = 'PENDIENTE' "
                + "AND fecha >= ?", ps -> {
                    ps.setLong(1, pacienteId);
                    ps.setObject(2, desde);
                }, rs -> rs.getLong("n")).orElse(0L);
    }

    /**
     * @param doctorId doctor id
     * @param desde    first day (inclusive)
     * @return pending or in-progress appointments of that doctor from that day on
     */
    public long contarActivasDeDoctorDesde(final long doctorId, final LocalDate desde) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM citas WHERE doctor_id = ? AND estado IN ('PENDIENTE', 'EN_CURSO') "
                + "AND fecha >= ?", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, desde);
                }, rs -> rs.getLong("n")).orElse(0L);
    }

    /**
     * @param desde first day (inclusive)
     * @return pending or in-progress appointments of the whole center from that day on
     */
    public long contarActivasDesde(final LocalDate desde) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM citas WHERE estado IN ('PENDIENTE', 'EN_CURSO') AND fecha >= ?",
                ps -> ps.setObject(1, desde), rs -> rs.getLong("n")).orElse(0L);
    }

    /**
     * Changes the state only if the appointment is still in the expected state.
     * This way, if someone else changed it meanwhile (for example the doctor
     * started it while the patient cancelled), the change is not overwritten.
     *
     * @param id                 appointment id
     * @param desde              expected current state
     * @param hasta              new state
     * @param motivoCancelacion  cancellation reason; stored only when cancelling
     * @return true if the change was applied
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
     * Whether the doctor has any non-cancelled appointment with that patient.
     * It is the condition for the doctor to see the patient's clinical record.
     *
     * @param doctorId   doctor id
     * @param pacienteId patient id
     * @return true if such an appointment exists
     */
    public boolean existeCitaEntre(final long doctorId, final long pacienteId) {
        return !jdbc.query("SELECT 1 FROM citas WHERE doctor_id = ? AND paciente_id = ? AND estado <> 'CANCELADA' "
                + "LIMIT 1", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setLong(2, pacienteId);
                }, rs -> 1).isEmpty();
    }

    /**
     * Hours with an active appointment for a doctor on a day; used to hide
     * unavailable slots.
     *
     * @param doctorId doctor id
     * @param fecha    day
     * @return the occupied hours, sorted
     */
    public List<LocalTime> horasOcupadas(final long doctorId, final LocalDate fecha) {
        return jdbc.query("SELECT hora FROM citas WHERE doctor_id = ? AND fecha = ? AND estado <> 'CANCELADA' "
                + "ORDER BY hora", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setObject(2, fecha);
                }, rs -> rs.getObject("hora", LocalTime.class));
    }

    /**
     * Changes the state. The reason is only stored when cancelling. Which
     * changes are allowed is decided by the appointment service.
     *
     * @param id                 appointment id
     * @param nuevoEstado        new state
     * @param motivoCancelacion  cancellation reason; stored only when cancelling
     * @return true if the appointment exists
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
     * Moves a pending appointment to another date and time.
     *
     * @param id    appointment id
     * @param fecha new date
     * @param hora  new slot start
     * @return true if it moved; false if the appointment does not exist or is no longer pending
     * @throws com.saludxpert.db.ClaveDuplicadaException if the new slot is taken
     */
    public boolean reprogramar(final long id, final LocalDate fecha, final LocalTime hora) {
        return jdbc.update("UPDATE citas SET fecha = ?, hora = ? WHERE id = ? AND estado = 'PENDIENTE'", ps -> {
            ps.setObject(1, fecha);
            ps.setObject(2, hora);
            ps.setLong(3, id);
        }) > 0;
    }

    /**
     * Appointments per doctor between two days (both inclusive), for the
     * administrator's report.
     *
     * @param desde first day
     * @param hasta last day
     * @return one row per doctor with appointments, most appointments first
     */
    public List<CitasPorDoctor> contarPorDoctor(final LocalDate desde, final LocalDate hasta) {
        return jdbc.query("SELECT CONCAT(d.nombre, ' ', d.apellidos) AS doctor_nombre, e.nombre AS especialidad, "
                + "COUNT(*) AS total, SUM(c.estado = 'CANCELADA') AS canceladas, "
                + "SUM(c.estado = 'FINALIZADA') AS atendidas "
                + "FROM citas c JOIN doctores d ON d.id = c.doctor_id "
                + "JOIN especialidades e ON e.id = d.especialidad_id "
                + "WHERE c.fecha BETWEEN ? AND ? "
                + "GROUP BY d.id, doctor_nombre, e.nombre ORDER BY total DESC, doctor_nombre",
                ps -> {
                    ps.setObject(1, desde);
                    ps.setObject(2, hasta);
                }, rs -> new CitasPorDoctor(
                        rs.getString("doctor_nombre"),
                        rs.getString("especialidad"),
                        rs.getLong("total"),
                        rs.getLong("canceladas"),
                        rs.getLong("atendidas")));
    }

    /**
     * Appointments per day between two days (both inclusive), for the
     * administrator's report. Days without appointments do not appear.
     *
     * @param desde first day
     * @param hasta last day
     * @return one row per day with appointments, by date
     */
    public List<CitasPorDia> contarPorDia(final LocalDate desde, final LocalDate hasta) {
        return jdbc.query("SELECT fecha, COUNT(*) AS total, SUM(estado = 'CANCELADA') AS canceladas "
                + "FROM citas WHERE fecha BETWEEN ? AND ? GROUP BY fecha ORDER BY fecha",
                ps -> {
                    ps.setObject(1, desde);
                    ps.setObject(2, hasta);
                }, rs -> new CitasPorDia(
                        rs.getObject("fecha", LocalDate.class),
                        rs.getLong("total"),
                        rs.getLong("canceladas")));
    }
}
