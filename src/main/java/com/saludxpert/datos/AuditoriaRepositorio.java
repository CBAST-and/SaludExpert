package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.RegistroAuditoria;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Audit trail ({@code auditoria}). Append-only: lines are inserted and read,
 * never edited or deleted.
 */
public final class AuditoriaRepositorio {

    private static final String SELECT = "SELECT a.id, a.usuario_id, a.accion, a.entidad, a.entidad_id, a.detalle, "
            + "a.creado_en, u.correo AS usuario_correo FROM auditoria a "
            + "LEFT JOIN usuarios u ON u.id = a.usuario_id";

    private static final RowMapper<RegistroAuditoria> MAPPER = rs -> {
        final long usuario = rs.getLong("usuario_id");
        final Long usuarioId = rs.wasNull() ? null : usuario;
        final long entidadRaw = rs.getLong("entidad_id");
        final Long entidadId = rs.wasNull() ? null : entidadRaw;
        return new RegistroAuditoria(
                rs.getLong("id"),
                usuarioId,
                rs.getString("usuario_correo"),
                AccionAuditoria.valueOf(rs.getString("accion")),
                rs.getString("entidad"),
                entidadId,
                rs.getString("detalle"),
                rs.getObject("creado_en", LocalDateTime.class));
    };

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public AuditoriaRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Appends one line. The caller supplies the timestamp so a single clock is
     * used across the operation.
     *
     * @param usuarioId account that performed the action, or null
     * @param accion    what was done
     * @param entidad   affected table or concept
     * @param entidadId id of the affected row, or null
     * @param detalle   detail without passwords or health data, or null
     * @param cuando    when it happened
     */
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

    /**
     * @param limite maximum number of lines
     * @return the most recent lines, newest first
     */
    public List<RegistroAuditoria> listarRecientes(final int limite) {
        return jdbc.query(SELECT + " ORDER BY a.id DESC LIMIT ?", ps -> ps.setInt(1, limite), MAPPER);
    }

    /**
     * @param entidad   affected table or concept
     * @param entidadId id of the affected row
     * @return lines about that entity, newest first
     */
    public List<RegistroAuditoria> listarPorEntidad(final String entidad, final long entidadId) {
        return jdbc.query(SELECT + " WHERE a.entidad = ? AND a.entidad_id = ? ORDER BY a.id DESC", ps -> {
            ps.setString(1, entidad);
            ps.setLong(2, entidadId);
        }, MAPPER);
    }
}
