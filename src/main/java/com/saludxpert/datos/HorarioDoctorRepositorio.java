package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.TramoHorario;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

/**
 * Horario propio de cada doctor. Un doctor sin ninguna fila atiende en el horario del centro;
 * uno con filas atiende solo los días y horas indicados.
 */
public final class HorarioDoctorRepositorio {

    private static final RowMapper<TramoHorario> TRAMO = rs -> new TramoHorario(
            DayOfWeek.of(rs.getInt("dia_semana")),
            rs.getObject("desde", LocalTime.class),
            rs.getObject("hasta", LocalTime.class));

    private final Jdbc jdbc;

    public HorarioDoctorRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public List<TramoHorario> listar(final long doctorId) {
        return jdbc.query("SELECT dia_semana, desde, hasta FROM horario_doctor WHERE doctor_id = ? "
                + "ORDER BY dia_semana, desde", ps -> ps.setLong(1, doctorId), TRAMO);
    }

    public boolean tieneHorarioPropio(final long doctorId) {
        return !jdbc.query("SELECT 1 FROM horario_doctor WHERE doctor_id = ? LIMIT 1",
                ps -> ps.setLong(1, doctorId), rs -> 1).isEmpty();
    }

    /** Reemplaza el horario del doctor de golpe. Una lista vacía devuelve al doctor al horario del centro. */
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
