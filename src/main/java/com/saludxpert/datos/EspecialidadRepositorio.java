package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.db.StatementBinder;
import com.saludxpert.dominio.Especialidad;
import java.util.List;
import java.util.Optional;

/** Specialty catalog ({@code especialidades}). */
public final class EspecialidadRepositorio {

    private static final String SELECT = "SELECT id, nombre, descripcion FROM especialidades";

    private static final RowMapper<Especialidad> MAPPER = rs ->
            new Especialidad(rs.getLong("id"), rs.getString("nombre"), rs.getString("descripcion"));

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public EspecialidadRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /** @return every specialty, ordered by name */
    public List<Especialidad> listar() {
        return jdbc.query(SELECT + " ORDER BY nombre", StatementBinder.NONE, MAPPER);
    }

    /**
     * @param id specialty id
     * @return the specialty, or empty
     */
    public Optional<Especialidad> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    /**
     * Looks up by exact name (the database collation ignores case and accents).
     *
     * @param nombre specialty name
     * @return the specialty, or empty
     */
    public Optional<Especialidad> buscarPorNombre(final String nombre) {
        return jdbc.queryOne(SELECT + " WHERE nombre = ?", ps -> ps.setString(1, nombre.trim()), MAPPER);
    }

    /**
     * Creates a specialty.
     *
     * @param nombre      name (trimmed)
     * @param descripcion description, or null/blank for none
     * @return the stored specialty with its generated id
     * @throws com.saludxpert.db.ClaveDuplicadaException if the name already exists
     */
    public Especialidad insertar(final String nombre, final String descripcion) {
        final long id = jdbc.insert("INSERT INTO especialidades (nombre, descripcion) VALUES (?, ?)", ps -> {
            ps.setString(1, nombre.trim());
            Params.setString(ps, 2, descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
        });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("La especialidad recién creada no se encuentra."));
    }

    /**
     * Updates name and description.
     *
     * @param id          specialty id
     * @param nombre      new name (trimmed)
     * @param descripcion new description, or null/blank for none
     * @return true if the specialty exists
     * @throws com.saludxpert.db.ClaveDuplicadaException if another specialty already has that name
     */
    public boolean actualizar(final long id, final String nombre, final String descripcion) {
        return jdbc.update("UPDATE especialidades SET nombre = ?, descripcion = ? WHERE id = ?", ps -> {
            ps.setString(1, nombre.trim());
            Params.setString(ps, 2, descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
            ps.setLong(3, id);
        }) > 0;
    }

    /**
     * Deletes a specialty.
     *
     * @param id specialty id
     * @return true if it existed
     * @throws com.saludxpert.db.DbException if some doctor still uses the specialty
     *         (foreign key)
     */
    public boolean eliminar(final long id) {
        return jdbc.update("DELETE FROM especialidades WHERE id = ?", ps -> ps.setLong(1, id)) > 0;
    }
}
