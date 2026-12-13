package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.Especialidad;
import java.util.List;
import java.util.Optional;

/** Catálogo de especialidades. */
public final class EspecialidadRepositorio {

    private static final String SELECT = "SELECT id, nombre, descripcion FROM especialidades";

    private static final RowMapper<Especialidad> MAPPER = rs ->
            new Especialidad(rs.getLong("id"), rs.getString("nombre"), rs.getString("descripcion"));

    private final Jdbc jdbc;

    public EspecialidadRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public List<Especialidad> listar() {
        return jdbc.query(SELECT + " ORDER BY nombre", com.saludxpert.db.StatementBinder.NONE, MAPPER);
    }

    public Optional<Especialidad> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    /** La búsqueda no distingue mayúsculas ni acentos. */
    public Optional<Especialidad> buscarPorNombre(final String nombre) {
        return jdbc.queryOne(SELECT + " WHERE nombre = ?", ps -> ps.setString(1, nombre.trim()), MAPPER);
    }

    /** @throws com.saludxpert.db.ClaveDuplicadaException si ya existe una con ese nombre */
    public Especialidad insertar(final String nombre, final String descripcion) {
        final long id = jdbc.insert("INSERT INTO especialidades (nombre, descripcion) VALUES (?, ?)", ps -> {
            ps.setString(1, nombre.trim());
            Params.setString(ps, 2, descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
        });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("La especialidad recién creada no se encuentra."));
    }

    /**
     * @return true si la especialidad existe
     * @throws com.saludxpert.db.ClaveDuplicadaException si otra especialidad ya tiene ese nombre
     */
    public boolean actualizar(final long id, final String nombre, final String descripcion) {
        return jdbc.update("UPDATE especialidades SET nombre = ?, descripcion = ? WHERE id = ?", ps -> {
            ps.setString(1, nombre.trim());
            Params.setString(ps, 2, descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
            ps.setLong(3, id);
        }) > 0;
    }

    /**
     * @return true si existía
     * @throws com.saludxpert.db.DbException si algún doctor todavía usa la especialidad
     */
    public boolean eliminar(final long id) {
        return jdbc.update("DELETE FROM especialidades WHERE id = ?", ps -> ps.setLong(1, id)) > 0;
    }
}
