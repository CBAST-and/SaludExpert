package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.EsperaDetalle;
import com.saludxpert.dominio.ListaEspera;
import com.saludxpert.dominio.NuevaEspera;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Waiting list ({@code lista_espera}). One active request per patient, in
 * arrival order.
 */
public final class ListaEsperaRepositorio {

    private static final String SELECT = "SELECT id, paciente_id, especialidad_id, doctor_id, nota, creada_en "
            + "FROM lista_espera";

    private static final RowMapper<ListaEspera> MAPPER = rs -> new ListaEspera(
            rs.getLong("id"),
            rs.getLong("paciente_id"),
            rs.getLong("especialidad_id"),
            rs.getObject("doctor_id", Long.class),
            rs.getString("nota"),
            rs.getObject("creada_en", LocalDateTime.class));

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public ListaEsperaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Adds a request.
     *
     * @param datos validated request
     * @return the stored request
     * @throws com.saludxpert.db.ClaveDuplicadaException if the patient is already waiting
     */
    public ListaEspera agregar(final NuevaEspera datos) {
        final long id = jdbc.insert("INSERT INTO lista_espera (paciente_id, especialidad_id, doctor_id, nota) "
                + "VALUES (?, ?, ?, ?)", ps -> {
                    ps.setLong(1, datos.pacienteId());
                    ps.setLong(2, datos.especialidadId());
                    if (datos.doctorId() == null) {
                        ps.setNull(3, Types.BIGINT);
                    } else {
                        ps.setLong(3, datos.doctorId());
                    }
                    Params.setString(ps, 4, datos.nota());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("La entrada recién creada no se encuentra."));
    }

    /**
     * @param id request id
     * @return the request, or empty if it does not exist
     */
    public Optional<ListaEspera> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    /**
     * @return the whole waiting list with names, in arrival order
     */
    public List<EsperaDetalle> listar() {
        return jdbc.query("SELECT l.id, l.paciente_id, l.especialidad_id, l.doctor_id, l.nota, l.creada_en, "
                + "CONCAT(p.nombre, ' ', p.apellido) AS paciente_nombre, e.nombre AS especialidad, "
                + "CONCAT(d.nombre, ' ', d.apellidos) AS doctor_nombre "
                + "FROM lista_espera l JOIN pacientes p ON p.id = l.paciente_id "
                + "JOIN especialidades e ON e.id = l.especialidad_id "
                + "LEFT JOIN doctores d ON d.id = l.doctor_id ORDER BY l.creada_en, l.id",
                ps -> { }, rs -> new EsperaDetalle(
                        MAPPER.map(rs),
                        rs.getString("paciente_nombre"),
                        rs.getString("especialidad"),
                        rs.getString("doctor_nombre")));
    }

    /**
     * @param id request id
     * @return true if it existed and was removed
     */
    public boolean quitar(final long id) {
        return jdbc.update("DELETE FROM lista_espera WHERE id = ?", ps -> ps.setLong(1, id)) > 0;
    }
}
