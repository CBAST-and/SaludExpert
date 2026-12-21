package com.saludxpert.servicios;

import com.saludxpert.datos.AuditoriaRepositorio;
import com.saludxpert.db.DbException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Record of who did what. There are two modes: {@link #registrar} does not
 * interrupt the operation if auditing fails (logins, account creation), while
 * {@link #registrarObligatorio} does, and is used when reading clinical data: if
 * the access cannot be recorded, the data is not delivered.
 *
 * <p>The detail must never include passwords or health data.
 */
public final class AuditoriaServicio {

    private static final Logger LOG = LoggerFactory.getLogger(AuditoriaServicio.class);
    private static final int LIMITE_MAXIMO = 500;

    private final AuditoriaRepositorio repositorio;
    private final Clock reloj;

    /**
     * @param repositorio audit-trail storage
     * @param reloj       clock used to timestamp entries (shared so tests control it)
     */
    public AuditoriaServicio(final AuditoriaRepositorio repositorio, final Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    /**
     * Best-effort audit: a storage failure is logged but does not abort the
     * caller's operation.
     *
     * @param usuarioId account that performed the action, or null
     * @param accion    what was done
     * @param entidad   affected table or concept
     * @param entidadId id of the affected row, or null
     * @param detalle   detail without sensitive data, or null
     */
    public void registrar(final Long usuarioId, final AccionAuditoria accion, final String entidad,
            final Long entidadId, final String detalle) {
        try {
            registrarObligatorio(usuarioId, accion, entidad, entidadId, detalle);
        } catch (DbException e) {
            LOG.warn("No se pudo registrar la auditoría de {}", accion, e);
        }
    }

    /**
     * Mandatory audit: if the entry cannot be stored, the exception propagates
     * and the caller must not complete its operation.
     *
     * @param usuarioId account that performed the action, or null
     * @param accion    what was done
     * @param entidad   affected table or concept
     * @param entidadId id of the affected row, or null
     * @param detalle   detail without sensitive data, or null
     * @throws DbException if the entry cannot be stored
     */
    public void registrarObligatorio(final Long usuarioId, final AccionAuditoria accion, final String entidad,
            final Long entidadId, final String detalle) {
        repositorio.insertar(usuarioId, accion, entidad, entidadId, detalle, LocalDateTime.now(reloj));
    }

    /**
     * Returns the most recent entries (newest first). Only the administrator may
     * see them.
     *
     * @param sesion caller session
     * @param limite maximum number of entries (clamped to 1-500)
     * @return the entries
     * @throws com.saludxpert.seguridad.AccesoDenegadoException if the role cannot view the audit trail
     */
    public List<RegistroAuditoria> listarRecientes(final Sesion sesion, final int limite) {
        sesion.exigir(Permiso.VER_AUDITORIA);
        return repositorio.listarRecientes(Math.max(1, Math.min(limite, LIMITE_MAXIMO)));
    }
}
