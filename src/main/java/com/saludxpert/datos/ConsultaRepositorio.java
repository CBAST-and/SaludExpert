package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.Consulta;
import com.saludxpert.dominio.ConsultaDetalle;
import com.saludxpert.dominio.NuevaConsulta;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Consultation notes ({@code consultas}). There is one consultation per
 * appointment; saving again replaces the text, so the doctor can correct it
 * while attending.
 */
public final class ConsultaRepositorio {

    private static final String SELECT = "SELECT id, cita_id, notas, indicaciones, creada_en FROM consultas";

    private static final RowMapper<Consulta> MAPPER = rs -> new Consulta(
            rs.getLong("id"),
            rs.getLong("cita_id"),
            rs.getString("notas"),
            rs.getString("indicaciones"),
            rs.getObject("creada_en", LocalDateTime.class));

    private static final RowMapper<ConsultaDetalle> DETALLE_MAPPER = rs -> new ConsultaDetalle(
            MAPPER.map(rs),
            rs.getObject("fecha", LocalDate.class),
            rs.getObject("hora", LocalTime.class),
            rs.getString("doctor_nombre"),
            rs.getString("especialidad"));

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public ConsultaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Inserts the consultation of an appointment or replaces its text.
     *
     * @param citaId appointment the consultation belongs to
     * @param datos  validated notes
     * @return the stored consultation
     */
    public Consulta guardar(final long citaId, final NuevaConsulta datos) {
        // VALUES(...) works on both MySQL 8 and MariaDB 10.5.
        jdbc.update("INSERT INTO consultas (cita_id, notas, indicaciones) VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE notas = VALUES(notas), indicaciones = VALUES(indicaciones), "
                + "actualizada_en = CURRENT_TIMESTAMP", ps -> {
                    ps.setLong(1, citaId);
                    ps.setString(2, datos.notas());
                    Params.setString(ps, 3, datos.indicaciones());
                });
        return buscarPorCita(citaId)
                .orElseThrow(() -> new IllegalStateException("La consulta recién guardada no se encuentra."));
    }

    /**
     * @param citaId appointment id
     * @return its consultation, or empty if the doctor has not recorded one
     */
    public Optional<Consulta> buscarPorCita(final long citaId) {
        return jdbc.queryOne(SELECT + " WHERE cita_id = ?", ps -> ps.setLong(1, citaId), MAPPER);
    }

    /**
     * @param pacienteId patient id
     * @return that patient's consultations with doctor data, newest first
     */
    public List<ConsultaDetalle> listarPorPaciente(final long pacienteId) {
        return jdbc.query("SELECT co.id, co.cita_id, co.notas, co.indicaciones, co.creada_en, c.fecha, c.hora, "
                + "CONCAT(d.nombre, ' ', d.apellidos) AS doctor_nombre, e.nombre AS especialidad "
                + "FROM consultas co JOIN citas c ON c.id = co.cita_id "
                + "JOIN doctores d ON d.id = c.doctor_id JOIN especialidades e ON e.id = d.especialidad_id "
                + "WHERE c.paciente_id = ? ORDER BY c.fecha DESC, c.hora DESC",
                ps -> ps.setLong(1, pacienteId), DETALLE_MAPPER);
    }
}
