package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.NuevoUsuario;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Cuentas de acceso. Reemplaza a IniciarSesionDAO y UsuariosDAO. */
public final class UsuarioRepositorio {

    private static final String SELECT = "SELECT id, correo, password_hash, rol, activo, "
            + "debe_cambiar_password, intentos_fallidos, bloqueado_hasta, ultimo_acceso, creado_en FROM usuarios";

    private static final RowMapper<Usuario> MAPPER = rs -> new Usuario(
            rs.getLong("id"),
            new Correo(rs.getString("correo")),
            new PasswordHash(rs.getString("password_hash")),
            Rol.valueOf(rs.getString("rol")),
            rs.getBoolean("activo"),
            rs.getBoolean("debe_cambiar_password"),
            rs.getInt("intentos_fallidos"),
            rs.getObject("bloqueado_hasta", LocalDateTime.class),
            rs.getObject("ultimo_acceso", LocalDateTime.class),
            rs.getObject("creado_en", LocalDateTime.class));

    private final Jdbc jdbc;

    public UsuarioRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Usuario> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    public Optional<Usuario> buscarPorCorreo(final Correo correo) {
        return jdbc.queryOne(SELECT + " WHERE correo = ?", ps -> ps.setString(1, correo.valor()), MAPPER);
    }

    public boolean existeCorreo(final Correo correo) {
        return !jdbc.query("SELECT 1 FROM usuarios WHERE correo = ?",
                ps -> ps.setString(1, correo.valor()), rs -> 1).isEmpty();
    }

    public List<Usuario> listarPorRol(final Rol rol) {
        return jdbc.query(SELECT + " WHERE rol = ? ORDER BY correo", ps -> ps.setString(1, rol.name()), MAPPER);
    }

    /** Cuántas cuentas activas hay con ese rol. */
    public long contarActivosPorRol(final Rol rol) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM usuarios WHERE rol = ? AND activo = 1",
                ps -> ps.setString(1, rol.name()), rs -> rs.getLong("n")).orElse(0L);
    }

    /**
     * Crea la cuenta.
     *
     * @throws com.saludxpert.db.ClaveDuplicadaException si el correo ya existe (sin distinguir mayúsculas)
     */
    public Usuario insertar(final NuevoUsuario nuevo) {
        final long id = jdbc.insert(
                "INSERT INTO usuarios (correo, password_hash, rol, debe_cambiar_password) VALUES (?, ?, ?, ?)",
                ps -> {
                    ps.setString(1, nuevo.correo().valor());
                    ps.setString(2, nuevo.passwordHash().valor());
                    ps.setString(3, nuevo.rol().name());
                    ps.setBoolean(4, nuevo.debeCambiarPassword());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("La cuenta recién creada no se encuentra."));
    }

    /**
     * Suma un intento fallido y, si con él se llega a {@code maxIntentos}, bloquea la cuenta
     * hasta {@code bloquearHasta}. La hora la calcula quien llama, para usar un solo reloj.
     */
    public void registrarIntentoFallido(final long id, final int maxIntentos, final LocalDateTime bloquearHasta) {
        // bloqueado_hasta va primero: usa el valor anterior de intentos_fallidos, sin depender
        // del orden en que cada motor evalúa las asignaciones.
        jdbc.update("UPDATE usuarios SET bloqueado_hasta = IF(intentos_fallidos + 1 >= ?, ?, bloqueado_hasta), "
                + "intentos_fallidos = intentos_fallidos + 1 WHERE id = ?", ps -> {
                    ps.setInt(1, maxIntentos);
                    ps.setObject(2, bloquearHasta);
                    ps.setLong(3, id);
                });
    }

    /** Inicio de sesión correcto: borra los intentos fallidos y el bloqueo. */
    public void registrarAccesoExitoso(final long id, final LocalDateTime ahora) {
        jdbc.update("UPDATE usuarios SET intentos_fallidos = 0, bloqueado_hasta = NULL, ultimo_acceso = ? WHERE id = ?",
                ps -> {
                    ps.setObject(1, ahora);
                    ps.setLong(2, id);
                });
    }

    /** Borra los intentos fallidos y el bloqueo (por ejemplo, cuando el bloqueo ya expiró). */
    public void reiniciarIntentos(final long id) {
        jdbc.update("UPDATE usuarios SET intentos_fallidos = 0, bloqueado_hasta = NULL WHERE id = ?",
                ps -> ps.setLong(1, id));
    }

    public void cambiarPassword(final long id, final PasswordHash nuevoHash, final boolean debeCambiar) {
        jdbc.update("UPDATE usuarios SET password_hash = ?, debe_cambiar_password = ?, "
                + "intentos_fallidos = 0, bloqueado_hasta = NULL WHERE id = ?", ps -> {
                    ps.setString(1, nuevoHash.valor());
                    ps.setBoolean(2, debeCambiar);
                    ps.setLong(3, id);
                });
    }

    /** Reemplaza el hash sin tocar nada más (por ejemplo, al actualizarlo a parámetros más fuertes). */
    public void actualizarHash(final long id, final PasswordHash nuevoHash) {
        jdbc.update("UPDATE usuarios SET password_hash = ? WHERE id = ?", ps -> {
            ps.setString(1, nuevoHash.valor());
            ps.setLong(2, id);
        });
    }

    /** Las cuentas no se borran: se desactivan. */
    public boolean establecerActivo(final long id, final boolean activo) {
        return jdbc.update("UPDATE usuarios SET activo = ? WHERE id = ?", ps -> {
            ps.setBoolean(1, activo);
            ps.setLong(2, id);
        }) > 0;
    }
}
