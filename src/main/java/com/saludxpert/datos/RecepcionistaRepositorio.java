package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.db.StatementBinder;
import com.saludxpert.dominio.CambiosRecepcionista;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Telefono;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Perfiles de recepcionista. */
public final class RecepcionistaRepositorio {

    private static final String SELECT = "SELECT r.id, r.usuario_id, r.nombre, r.apellidos, r.cedula, r.telefono, "
            + "r.genero, r.fecha_nacimiento, r.registrado_en, u.correo, u.activo FROM recepcionistas r "
            + "JOIN usuarios u ON u.id = r.usuario_id";

    private static final String ORDEN = " ORDER BY r.apellidos, r.nombre";

    private static final RowMapper<Recepcionista> MAPPER = rs -> new Recepcionista(
            rs.getLong("id"),
            rs.getLong("usuario_id"),
            rs.getString("nombre"),
            rs.getString("apellidos"),
            new Cedula(rs.getString("cedula")),
            new Telefono(rs.getString("telefono")),
            Genero.valueOf(rs.getString("genero")),
            rs.getObject("fecha_nacimiento", LocalDate.class),
            new Correo(rs.getString("correo")),
            rs.getBoolean("activo"),
            rs.getObject("registrado_en", LocalDateTime.class));

    private final Jdbc jdbc;

    public RecepcionistaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Recepcionista> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE r.id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    public Optional<Recepcionista> buscarPorUsuarioId(final long usuarioId) {
        return jdbc.queryOne(SELECT + " WHERE r.usuario_id = ?", ps -> ps.setLong(1, usuarioId), MAPPER);
    }

    public List<Recepcionista> listar() {
        return jdbc.query(SELECT + ORDEN, StatementBinder.NONE, MAPPER);
    }

    /** Busca por nombre completo. No distingue mayúsculas ni acentos, y % o _ no son comodines. */
    public List<Recepcionista> buscar(final String texto) {
        return jdbc.query(SELECT + " WHERE CONCAT(r.nombre, ' ', r.apellidos) LIKE ? ESCAPE '" + Busqueda.ESCAPE
                + "'" + ORDEN, ps -> ps.setString(1, Busqueda.contiene(texto)), MAPPER);
    }

    /** @throws com.saludxpert.db.ClaveDuplicadaException si la cédula o la cuenta ya tienen perfil */
    public Recepcionista insertar(final long usuarioId, final NuevaRecepcionista nueva) {
        final long id = jdbc.insert("INSERT INTO recepcionistas (usuario_id, nombre, apellidos, cedula, telefono, "
                + "genero, fecha_nacimiento) VALUES (?, ?, ?, ?, ?, ?, ?)", ps -> {
                    ps.setLong(1, usuarioId);
                    ps.setString(2, nueva.nombre());
                    ps.setString(3, nueva.apellidos());
                    ps.setString(4, nueva.cedula().valor());
                    ps.setString(5, nueva.telefono().valor());
                    ps.setString(6, nueva.genero().name());
                    Params.setFecha(ps, 7, nueva.fechaNacimiento());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("La recepcionista recién creada no se encuentra."));
    }

    /** @return true si la recepcionista existe */
    public boolean actualizar(final long id, final CambiosRecepcionista c) {
        return jdbc.update("UPDATE recepcionistas SET nombre = ?, apellidos = ?, telefono = ?, genero = ?, fecha_nacimiento = ? "
                + "WHERE id = ?", ps -> {
                    ps.setString(1, c.nombre());
                    ps.setString(2, c.apellidos());
                    ps.setString(3, c.telefono().valor());
                    ps.setString(4, c.genero().name());
                    Params.setFecha(ps, 5, c.fechaNacimiento());
                    ps.setLong(6, id);
                }) > 0;
    }

    public boolean actualizarTelefono(final long id, final Telefono telefono) {
        return jdbc.update("UPDATE recepcionistas SET telefono = ? WHERE id = ?", ps -> {
            ps.setString(1, telefono.valor());
            ps.setLong(2, id);
        }) > 0;
    }
}
