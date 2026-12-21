package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.db.StatementBinder;
import com.saludxpert.dominio.CambiosDoctor;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.Telefono;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Perfiles de doctor. "Activo" significa que la cuenta del doctor está activa. */
public final class DoctorRepositorio {

    private static final String SELECT = "SELECT d.id, d.usuario_id, d.nombre, d.apellidos, d.cedula, d.telefono, "
            + "d.genero, d.fecha_nacimiento, d.registrado_en, u.correo, u.activo, e.id AS esp_id, e.nombre AS esp_nombre, "
            + "e.descripcion AS esp_descripcion FROM doctores d JOIN usuarios u ON u.id = d.usuario_id "
            + "JOIN especialidades e ON e.id = d.especialidad_id";

    private static final String ORDEN = " ORDER BY d.apellidos, d.nombre";

    private static final RowMapper<Doctor> MAPPER = rs -> new Doctor(
            rs.getLong("id"),
            rs.getLong("usuario_id"),
            rs.getString("nombre"),
            rs.getString("apellidos"),
            new Cedula(rs.getString("cedula")),
            new Telefono(rs.getString("telefono")),
            Genero.valueOf(rs.getString("genero")),
            rs.getObject("fecha_nacimiento", LocalDate.class),
            new Especialidad(rs.getLong("esp_id"), rs.getString("esp_nombre"), rs.getString("esp_descripcion")),
            new Correo(rs.getString("correo")),
            rs.getBoolean("activo"),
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

    /** Todos los doctores, activos o no (para el administrador). */
    public List<Doctor> listar() {
        return jdbc.query(SELECT + ORDEN, StatementBinder.NONE, MAPPER);
    }

    /** Solo los doctores con la cuenta activa (los que se pueden elegir para una cita). */
    public List<Doctor> listarActivos() {
        return jdbc.query(SELECT + " WHERE u.activo = 1" + ORDEN, StatementBinder.NONE, MAPPER);
    }

    public List<Doctor> listarPorEspecialidad(final long especialidadId) {
        return jdbc.query(SELECT + " WHERE d.especialidad_id = ?" + ORDEN, ps -> ps.setLong(1, especialidadId), MAPPER);
    }

    public List<Doctor> listarActivosPorEspecialidad(final long especialidadId) {
        return jdbc.query(SELECT + " WHERE u.activo = 1 AND d.especialidad_id = ?" + ORDEN,
                ps -> ps.setLong(1, especialidadId), MAPPER);
    }

    /** Busca por nombre completo. No distingue mayúsculas ni acentos, y % o _ no son comodines. */
    public List<Doctor> buscar(final String texto) {
        return jdbc.query(SELECT + " WHERE CONCAT(d.nombre, ' ', d.apellidos) LIKE ? ESCAPE '" + Busqueda.ESCAPE
                + "'" + ORDEN, ps -> ps.setString(1, Busqueda.contiene(texto)), MAPPER);
    }

    public long contarPorEspecialidad(final long especialidadId) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM doctores WHERE especialidad_id = ?",
                ps -> ps.setLong(1, especialidadId), rs -> rs.getLong("n")).orElse(0L);
    }

    /** @throws com.saludxpert.db.ClaveDuplicadaException si la cédula o la cuenta ya tienen perfil */
    public Doctor insertar(final long usuarioId, final NuevoDoctor nuevo) {
        final long id = jdbc.insert("INSERT INTO doctores (usuario_id, nombre, apellidos, cedula, telefono, genero, "
                + "fecha_nacimiento, especialidad_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", ps -> {
                    ps.setLong(1, usuarioId);
                    ps.setString(2, nuevo.nombre());
                    ps.setString(3, nuevo.apellidos());
                    ps.setString(4, nuevo.cedula().valor());
                    ps.setString(5, nuevo.telefono().valor());
                    ps.setString(6, nuevo.genero().name());
                    Params.setFecha(ps, 7, nuevo.fechaNacimiento());
                    ps.setLong(8, nuevo.especialidadId());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("El doctor recién creado no se encuentra."));
    }

    /** @return true si el doctor existe */
    public boolean actualizar(final long id, final CambiosDoctor c) {
        return jdbc.update("UPDATE doctores SET nombre = ?, apellidos = ?, telefono = ?, genero = ?, fecha_nacimiento = ?, "
                + "especialidad_id = ? WHERE id = ?", ps -> {
                    ps.setString(1, c.nombre());
                    ps.setString(2, c.apellidos());
                    ps.setString(3, c.telefono().valor());
                    ps.setString(4, c.genero().name());
                    Params.setFecha(ps, 5, c.fechaNacimiento());
                    ps.setLong(6, c.especialidadId());
                    ps.setLong(7, id);
                }) > 0;
    }

    public boolean actualizarTelefono(final long id, final Telefono telefono) {
        return jdbc.update("UPDATE doctores SET telefono = ? WHERE id = ?", ps -> {
            ps.setString(1, telefono.valor());
            ps.setLong(2, id);
        }) > 0;
    }
}
