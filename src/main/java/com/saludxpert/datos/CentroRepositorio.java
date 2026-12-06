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

/** Configuración del centro, su horario semanal y sus días cerrados. */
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

    public CentroRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /** @throws IllegalStateException si la fila de configuración no existe (las migraciones no se aplicaron) */
    public ConfiguracionCentro obtenerConfiguracion() {
        return jdbc.queryOne("SELECT nombre, duracion_franja_min, antelacion_minima_min, dias_max_anticipacion, "
                + "horas_limite_cancelacion, max_citas_pendientes, zona_horaria FROM centro WHERE id = 1",
                StatementBinder.NONE, CONFIGURACION)
                .orElseThrow(() -> new IllegalStateException(
                        "Falta la configuración del centro: ¿se aplicaron las migraciones de la base de datos?"));
    }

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

    /** Horario semanal del centro, ordenado por día y hora. */
    public List<TramoHorario> listarHorario() {
        return jdbc.query("SELECT dia_semana, desde, hasta FROM horario_centro ORDER BY dia_semana, desde",
                StatementBinder.NONE, TRAMO);
    }

    /** Reemplaza todo el horario semanal de golpe (todo o nada). */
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

    public List<DiaCerrado> listarDiasCerrados(final LocalDate desde, final LocalDate hasta) {
        return jdbc.query("SELECT fecha, motivo FROM dias_cerrados WHERE fecha BETWEEN ? AND ? ORDER BY fecha",
                ps -> {
                    ps.setObject(1, desde);
                    ps.setObject(2, hasta);
                }, DIA_CERRADO);
    }

    public Optional<DiaCerrado> buscarDiaCerrado(final LocalDate fecha) {
        return jdbc.queryOne("SELECT fecha, motivo FROM dias_cerrados WHERE fecha = ?",
                ps -> ps.setObject(1, fecha), DIA_CERRADO);
    }

    /** @throws com.saludxpert.db.ClaveDuplicadaException si ese día ya está cerrado */
    public void agregarDiaCerrado(final DiaCerrado dia) {
        jdbc.update("INSERT INTO dias_cerrados (fecha, motivo) VALUES (?, ?)", ps -> {
            ps.setObject(1, dia.fecha());
            ps.setString(2, dia.motivo());
        });
    }

    /** @return true si ese día estaba cerrado */
    public boolean quitarDiaCerrado(final LocalDate fecha) {
        return jdbc.update("DELETE FROM dias_cerrados WHERE fecha = ?", ps -> ps.setObject(1, fecha)) > 0;
    }
}
