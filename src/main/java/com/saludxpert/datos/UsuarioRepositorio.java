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

/** Access accounts ({@code usuarios}). Replaces v1's IniciarSesionDAO and UsuariosDAO. */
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

    /**
     * @param jdbc connection access
     */
    public UsuarioRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param id account id
     * @return the account, or empty if it does not exist
     */
    public Optional<Usuario> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    /**
     * @param correo normalized email
     * @return the account, or empty if it does not exist
     */
    public Optional<Usuario> buscarPorCorreo(final Correo correo) {
        return jdbc.queryOne(SELECT + " WHERE correo = ?", ps -> ps.setString(1, correo.valor()), MAPPER);
    }

    /**
     * @param correo normalized email
     * @return true if an account already uses that email (case-insensitively)
     */
    public boolean existeCorreo(final Correo correo) {
        return !jdbc.query("SELECT 1 FROM usuarios WHERE correo = ?",
                ps -> ps.setString(1, correo.valor()), rs -> 1).isEmpty();
    }

    /**
     * @param rol role to filter by
     * @return all accounts with that role, ordered by email
     */
    public List<Usuario> listarPorRol(final Rol rol) {
        return jdbc.query(SELECT + " WHERE rol = ? ORDER BY correo", ps -> ps.setString(1, rol.name()), MAPPER);
    }

    /**
     * Counts active accounts with a role.
     *
     * @param rol role to count
     * @return number of active accounts with that role
     */
    public long contarActivosPorRol(final Rol rol) {
        return jdbc.queryOne("SELECT COUNT(*) AS n FROM usuarios WHERE rol = ? AND activo = 1",
                ps -> ps.setString(1, rol.name()), rs -> rs.getLong("n")).orElse(0L);
    }

    /**
     * Creates the account.
     *
     * @param nuevo account data (email, hash, role, temporary-password flag)
     * @return the stored account with its generated id
     * @throws com.saludxpert.db.ClaveDuplicadaException if the email already exists (case-insensitive)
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
     * Adds a failed attempt and, if it reaches {@code maxIntentos}, locks the
     * account until {@code bloquearHasta}. The caller computes that time so a
     * single clock is used.
     *
     * @param id            account id
     * @param maxIntentos   attempts allowed before the lock
     * @param bloquearHasta moment when the lock expires
     */
    public void registrarIntentoFallido(final long id, final int maxIntentos, final LocalDateTime bloquearHasta) {
        // bloqueado_hasta is assigned first: it reads the previous value of intentos_fallidos,
        // so the result does not depend on the order the engine evaluates assignments.
        jdbc.update("UPDATE usuarios SET bloqueado_hasta = IF(intentos_fallidos + 1 >= ?, ?, bloqueado_hasta), "
                + "intentos_fallidos = intentos_fallidos + 1 WHERE id = ?", ps -> {
                    ps.setInt(1, maxIntentos);
                    ps.setObject(2, bloquearHasta);
                    ps.setLong(3, id);
                });
    }

    /**
     * Successful login: clears the failed attempts and the lock.
     *
     * @param id    account id
     * @param ahora current time, stored as last access
     */
    public void registrarAccesoExitoso(final long id, final LocalDateTime ahora) {
        jdbc.update("UPDATE usuarios SET intentos_fallidos = 0, bloqueado_hasta = NULL, ultimo_acceso = ? WHERE id = ?",
                ps -> {
                    ps.setObject(1, ahora);
                    ps.setLong(2, id);
                });
    }

    /**
     * Clears the failed attempts and the lock (for example, once the lock expired).
     *
     * @param id account id
     */
    public void reiniciarIntentos(final long id) {
        jdbc.update("UPDATE usuarios SET intentos_fallidos = 0, bloqueado_hasta = NULL WHERE id = ?",
                ps -> ps.setLong(1, id));
    }

    /**
     * Stores a new password hash and its temporary flag, clearing attempts and lock.
     *
     * @param id           account id
     * @param nuevoHash    new Argon2id hash
     * @param debeCambiar  whether the user must change it on next login
     */
    public void cambiarPassword(final long id, final PasswordHash nuevoHash, final boolean debeCambiar) {
        jdbc.update("UPDATE usuarios SET password_hash = ?, debe_cambiar_password = ?, "
                + "intentos_fallidos = 0, bloqueado_hasta = NULL WHERE id = ?", ps -> {
                    ps.setString(1, nuevoHash.valor());
                    ps.setBoolean(2, debeCambiar);
                    ps.setLong(3, id);
                });
    }

    /**
     * Replaces the hash without touching anything else (for example, to upgrade
     * it to stronger parameters after a successful login).
     *
     * @param id        account id
     * @param nuevoHash new Argon2id hash
     */
    public void actualizarHash(final long id, final PasswordHash nuevoHash) {
        jdbc.update("UPDATE usuarios SET password_hash = ? WHERE id = ?", ps -> {
            ps.setString(1, nuevoHash.valor());
            ps.setLong(2, id);
        });
    }

    /**
     * Accounts are never deleted: they are deactivated.
     *
     * @param id     account id
     * @param activo true to reactivate, false to deactivate
     * @return true if the account existed
     */
    public boolean establecerActivo(final long id, final boolean activo) {
        return jdbc.update("UPDATE usuarios SET activo = ? WHERE id = ?", ps -> {
            ps.setBoolean(1, activo);
            ps.setLong(2, id);
        }) > 0;
    }
}
