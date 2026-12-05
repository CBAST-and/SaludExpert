package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.db.StatementBinder;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.Telefono;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Perfiles de doctor. */
public final class DoctorRepositorio {

    private static final String SELECT = "SELECT d.id, d.usuario_id, d.nombre, d.apellidos, d.cedula, d.telefono, "
            + "d.genero, d.edad, d.registrado_en, e.id AS esp_id, e.nombre AS esp_nombre, "
            + "e.descripcion AS esp_descripcion FROM doctores d JOIN especialidades e ON e.id = d.especialidad_id";

    private static final RowMapper<Doctor> MAPPER = rs -> new Doctor(
            rs.getLong("id"),
            rs.getLong("usuario_id"),
            rs.getString("nombre"),
            rs.getString("apellidos"),
            new Cedula(rs.getString("cedula")),
            new Telefono(rs.getString("telefono")),
            Genero.valueOf(rs.getString("genero")),
            Params.getInteger(rs, "edad"),
            new Especialidad(rs.getLong("esp_id"), rs.getString("esp_nombre"), rs.getString("esp_descripcion")),
            rs.getObject("registrado_en", LocalDateTime.class));

    private final Jdbc jdbc;

    public DoctorRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Doctor> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE d.id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    public Optional<Doctor> buscarPorUsuarioId(final long usuarioId) {
        return jdbc.queryOne(SELECT + " WHERE d.usuario_id = ?", ps -> ps.setLong(1, usuarioId), MAPPER);
    }

    public List<Doctor> listar() {
        return jdbc.query(SELECT + " ORDER BY d.apellidos, d.nombre", StatementBinder.NONE, MAPPER);
    }

    public List<Doctor> listarPorEspecialidad(final long especialidadId) {
        return jdbc.query(SELECT + " WHERE d.especialidad_id = ? ORDER BY d.apellidos, d.nombre",
                ps -> ps.setLong(1, especialidadId), MAPPER);
    }

    /** Busca por nombre completo. No distingue mayúsculas ni acentos, y % o _ no son comodines. */
    public List<Doctor> buscar(final String texto) {
        return jdbc.query(SELECT + " WHERE CONCAT(d.nombre, ' ', d.apellidos) LIKE ? ESCAPE '" + Busqueda.ESCAPE
                + "' ORDER BY d.apellidos, d.nombre", ps -> ps.setString(1, Busqueda.contiene(texto)), MAPPER);
    }

    /** @throws com.saludxpert.db.ClaveDuplicadaException si la cédula o la cuenta ya tienen perfil */
    public Doctor insertar(final long usuarioId, final NuevoDoctor nuevo) {
        final long id = jdbc.insert("INSERT INTO doctores (usuario_id, nombre, apellidos, cedula, telefono, genero, "
                + "edad, especialidad_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", ps -> {
                    ps.setLong(1, usuarioId);
                    ps.setString(2, nuevo.nombre());
                    ps.setString(3, nuevo.apellidos());
                    ps.setString(4, nuevo.cedula().valor());
                    ps.setString(5, nuevo.telefono().valor());
                    ps.setString(6, nuevo.genero().name());
                    Params.setInteger(ps, 7, nuevo.edad());
                    ps.setLong(8, nuevo.especialidadId());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("El doctor recién creado no se encuentra."));
    }
}
