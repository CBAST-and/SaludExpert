package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.RowMapper;
import com.saludxpert.db.StatementBinder;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.dominio.TramoHorario;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/** Center configuration, its weekly schedule and its closed days. */
public final class CentroRepositorio {

    private static final RowMapper<ConfiguracionCentro> CONFIGURACION = rs -> new ConfiguracionCentro(
            rs.getString("nombre"),
            rs.getInt("duracion_franja_min"),
            rs.getInt("antelacion_minima_min"),
            rs.getInt("dias_max_anticipacion"),
            rs.getInt("horas_limite_cancelacion"),
            rs.getInt("max_citas_pendientes"),
            ConfiguracionCentro.zona(rs.getString("zona_horaria")));

    private static final RowMapper<TramoHorario> TRAMO = rs -> new TramoHorario(
            DayOfWeek.of(rs.getInt("dia_semana")),
            rs.getObject("desde", LocalTime.class),
            rs.getObject("hasta", LocalTime.class));

    private static final RowMapper<DiaCerrado> DIA_CERRADO = rs -> new DiaCerrado(
            rs.getObject("fecha", LocalDate.class), rs.getString("motivo"));

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public CentroRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Reads the single configuration row.
     *
     * @return the center configuration
     * @throws IllegalStateException if the row does not exist (migrations not applied)
     */
    public ConfiguracionCentro obtenerConfiguracion() {
        return jdbc.queryOne("SELECT nombre, duracion_franja_min, antelacion_minima_min, dias_max_anticipacion, "
                + "horas_limite_cancelacion, max_citas_pendientes, zona_horaria FROM centro WHERE id = 1",
                StatementBinder.NONE, CONFIGURACION)
                .orElseThrow(() -> new IllegalStateException(
                        "Falta la configuración del centro: ¿se aplicaron las migraciones de la base de datos?"));
    }

    /**
     * Overwrites the single configuration row.
     *
     * @param c validated configuration
     */
    public void guardarConfiguracion(final ConfiguracionCentro c) {
        jdbc.update("UPDATE centro SET nombre = ?, duracion_franja_min = ?, antelacion_minima_min = ?, "
                + "dias_max_anticipacion = ?, horas_limite_cancelacion = ?, max_citas_pendientes = ?, "
                + "zona_horaria = ? WHERE id = 1", ps -> {
                    ps.setString(1, c.nombre());
                    ps.setInt(2, c.duracionFranjaMin());
                    ps.setInt(3, c.antelacionMinimaMin());
                    ps.setInt(4, c.diasMaxAnticipacion());
                    ps.setInt(5, c.horasLimiteCancelacion());
                    ps.setInt(6, c.maxCitasPendientes());
                    ps.setString(7, c.zonaHoraria().getId());
                });
    }

    /**
     * Weekly schedule of the center.
     *
     * @return the shifts, ordered by weekday and start time
     */
    public List<TramoHorario> listarHorario() {
        return jdbc.query("SELECT dia_semana, desde, hasta FROM horario_centro ORDER BY dia_semana, desde",
                StatementBinder.NONE, TRAMO);
    }

    /**
     * Replaces the whole weekly schedule at once (all or nothing).
     *
     * @param tramos new shifts; an empty list means the center never opens
     */
    public void reemplazarHorario(final List<TramoHorario> tramos) {
        jdbc.runInTransaction(() -> {
            jdbc.update("DELETE FROM horario_centro", StatementBinder.NONE);
            for (final TramoHorario t : tramos) {
                jdbc.update("INSERT INTO horario_centro (dia_semana, desde, hasta) VALUES (?, ?, ?)", ps -> {
                    ps.setInt(1, t.dia().getValue());
                    ps.setObject(2, t.desde());
                    ps.setObject(3, t.hasta());
                });
            }
        });
    }

    /**
     * @param desde first day (inclusive)
     * @param hasta last day (inclusive)
     * @return closed days in that range, ordered by date
     */
    public List<DiaCerrado> listarDiasCerrados(final LocalDate desde, final LocalDate hasta) {
        return jdbc.query("SELECT fecha, motivo FROM dias_cerrados WHERE fecha BETWEEN ? AND ? ORDER BY fecha",
                ps -> {
                    ps.setObject(1, desde);
                    ps.setObject(2, hasta);
                }, DIA_CERRADO);
    }

    /**
     * @param fecha day
     * @return the closure of that day, or empty if the center is open
     */
    public Optional<DiaCerrado> buscarDiaCerrado(final LocalDate fecha) {
        return jdbc.queryOne("SELECT fecha, motivo FROM dias_cerrados WHERE fecha = ?",
                ps -> ps.setObject(1, fecha), DIA_CERRADO);
    }

    /**
     * Marks a day as closed.
     *
     * @param dia the closure
     * @throws com.saludxpert.db.ClaveDuplicadaException if that day is already closed
     */
    public void agregarDiaCerrado(final DiaCerrado dia) {
        jdbc.update("INSERT INTO dias_cerrados (fecha, motivo) VALUES (?, ?)", ps -> {
            ps.setObject(1, dia.fecha());
            ps.setString(2, dia.motivo());
        });
    }

    /**
     * @param fecha day
     * @return true if that day was closed
     */
    public boolean quitarDiaCerrado(final LocalDate fecha) {
        return jdbc.update("DELETE FROM dias_cerrados WHERE fecha = ?", ps -> ps.setObject(1, fecha)) > 0;
    }
}
