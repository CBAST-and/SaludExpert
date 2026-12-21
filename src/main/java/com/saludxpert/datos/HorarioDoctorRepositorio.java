package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.TramoHorario;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

/**
 * Per-doctor schedule ({@code horario_doctor}). A doctor with no rows works the
 * center schedule; one with rows works only the listed days and hours.
 */
public final class HorarioDoctorRepositorio {

    private static final RowMapper<TramoHorario> TRAMO = rs -> new TramoHorario(
            DayOfWeek.of(rs.getInt("dia_semana")),
            rs.getObject("desde", LocalTime.class),
            rs.getObject("hasta", LocalTime.class));

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public HorarioDoctorRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param doctorId doctor id
     * @return that doctor's own shifts, ordered by weekday and start time
     */
    public List<TramoHorario> listar(final long doctorId) {
        return jdbc.query("SELECT dia_semana, desde, hasta FROM horario_doctor WHERE doctor_id = ? "
                + "ORDER BY dia_semana, desde", ps -> ps.setLong(1, doctorId), TRAMO);
    }

    /**
     * @param doctorId doctor id
     * @return true if the doctor has at least one own shift (otherwise the center
     *         schedule applies)
     */
    public boolean tieneHorarioPropio(final long doctorId) {
        return !jdbc.query("SELECT 1 FROM horario_doctor WHERE doctor_id = ? LIMIT 1",
                ps -> ps.setLong(1, doctorId), rs -> 1).isEmpty();
    }

    /**
     * Replaces the doctor's schedule at once. An empty list returns the doctor to
     * the center schedule.
     *
     * @param doctorId doctor id
     * @param tramos   new shifts (all or nothing)
     */
    public void reemplazar(final long doctorId, final List<TramoHorario> tramos) {
        jdbc.runInTransaction(() -> {
            jdbc.update("DELETE FROM horario_doctor WHERE doctor_id = ?", ps -> ps.setLong(1, doctorId));
            for (final TramoHorario t : tramos) {
                jdbc.update("INSERT INTO horario_doctor (doctor_id, dia_semana, desde, hasta) VALUES (?, ?, ?, ?)", ps -> {
                    ps.setLong(1, doctorId);
                    ps.setInt(2, t.dia().getValue());
                    ps.setObject(3, t.desde());
                    ps.setObject(4, t.hasta());
                });
            }
        });
    }
}
