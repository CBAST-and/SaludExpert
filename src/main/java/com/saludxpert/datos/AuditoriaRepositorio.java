package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.RegistroAuditoria;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;

/** Registro de quién hizo qué. Solo se agregan líneas: nunca se editan ni se borran. */
public final class AuditoriaRepositorio {

    private static final String SELECT = "SELECT id, usuario_id, accion, entidad, entidad_id, detalle, creado_en "
            + "FROM auditoria";

    private static final RowMapper<RegistroAuditoria> MAPPER = rs -> {
        final long usuario = rs.getLong("usuario_id");
        final Long usuarioId = rs.wasNull() ? null : usuario;
        final long entidadRaw = rs.getLong("entidad_id");
        final Long entidadId = rs.wasNull() ? null : entidadRaw;
        return new RegistroAuditoria(
                rs.getLong("id"),
                usuarioId,
                AccionAuditoria.valueOf(rs.getString("accion")),
                rs.getString("entidad"),
                entidadId,
                rs.getString("detalle"),
                rs.getObject("creado_en", LocalDateTime.class));
    };

    private final Jdbc jdbc;

    public AuditoriaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public void insertar(final Long usuarioId, final AccionAuditoria accion, final String entidad,
            final Long entidadId, final String detalle, final LocalDateTime cuando) {
        jdbc.update("INSERT INTO auditoria (usuario_id, accion, entidad, entidad_id, detalle, creado_en) "
                + "VALUES (?, ?, ?, ?, ?, ?)", ps -> {
                    if (usuarioId == null) {
                        ps.setNull(1, Types.BIGINT);
                    } else {
                        ps.setLong(1, usuarioId);
                    }
                    ps.setString(2, accion.name());
                    ps.setString(3, entidad);
                    if (entidadId == null) {
                        ps.setNull(4, Types.BIGINT);
                    } else {
                        ps.setLong(4, entidadId);
                    }
                    Params.setString(ps, 5, detalle);
                    ps.setObject(6, cuando);
                });
    }

    /** Las líneas más recientes primero. */
    public List<RegistroAuditoria> listarRecientes(final int limite) {
        return jdbc.query(SELECT + " ORDER BY id DESC LIMIT ?", ps -> ps.setInt(1, limite), MAPPER);
    }

    public List<RegistroAuditoria> listarPorEntidad(final String entidad, final long entidadId) {
        return jdbc.query(SELECT + " WHERE entidad = ? AND entidad_id = ? ORDER BY id DESC", ps -> {
            ps.setString(1, entidad);
            ps.setLong(2, entidadId);
        }, MAPPER);
    }
}
