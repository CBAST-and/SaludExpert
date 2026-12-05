package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.db.StatementBinder;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Telefono;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Perfiles de recepcionista. */
public final class RecepcionistaRepositorio {

    private static final String SELECT = "SELECT id, usuario_id, nombre, apellidos, cedula, telefono, genero, edad, "
            + "registrado_en FROM recepcionistas";

    private static final RowMapper<Recepcionista> MAPPER = rs -> new Recepcionista(
            rs.getLong("id"),
            rs.getLong("usuario_id"),
            rs.getString("nombre"),
            rs.getString("apellidos"),
            new Cedula(rs.getString("cedula")),
            new Telefono(rs.getString("telefono")),
            Genero.valueOf(rs.getString("genero")),
            Params.getInteger(rs, "edad"),
            rs.getObject("registrado_en", LocalDateTime.class));

    private final Jdbc jdbc;

    public RecepcionistaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Recepcionista> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    public Optional<Recepcionista> buscarPorUsuarioId(final long usuarioId) {
        return jdbc.queryOne(SELECT + " WHERE usuario_id = ?", ps -> ps.setLong(1, usuarioId), MAPPER);
    }

    public List<Recepcionista> listar() {
        return jdbc.query(SELECT + " ORDER BY apellidos, nombre", StatementBinder.NONE, MAPPER);
    }

    /** Busca por nombre completo. No distingue mayúsculas ni acentos, y % o _ no son comodines. */
    public List<Recepcionista> buscar(final String texto) {
        return jdbc.query(SELECT + " WHERE CONCAT(nombre, ' ', apellidos) LIKE ? ESCAPE '" + Busqueda.ESCAPE
                + "' ORDER BY apellidos, nombre", ps -> ps.setString(1, Busqueda.contiene(texto)), MAPPER);
    }

    /** @throws com.saludxpert.db.ClaveDuplicadaException si la cédula o la cuenta ya tienen perfil */
    public Recepcionista insertar(final long usuarioId, final NuevaRecepcionista nueva) {
        final long id = jdbc.insert("INSERT INTO recepcionistas (usuario_id, nombre, apellidos, cedula, telefono, "
                + "genero, edad) VALUES (?, ?, ?, ?, ?, ?, ?)", ps -> {
                    ps.setLong(1, usuarioId);
                    ps.setString(2, nueva.nombre());
                    ps.setString(3, nueva.apellidos());
                    ps.setString(4, nueva.cedula().valor());
                    ps.setString(5, nueva.telefono().valor());
                    ps.setString(6, nueva.genero().name());
                    Params.setInteger(ps, 7, nueva.edad());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("La recepcionista recién creada no se encuentra."));
    }
}
