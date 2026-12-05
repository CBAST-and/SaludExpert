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
 * Registro de quién hizo qué. Hay dos modos:
 * {@link #registrar} no interrumpe la operación si la auditoría falla (inicios de sesión, altas);
 * {@link #registrarObligatorio} sí la interrumpe, y se usa al leer datos clínicos: si no se puede
 * dejar constancia del acceso, no se entrega el dato.
 *
 * <p>El detalle nunca debe incluir contraseñas ni datos de salud.
 */
public final class AuditoriaServicio {

    private static final Logger LOG = LoggerFactory.getLogger(AuditoriaServicio.class);
    private static final int LIMITE_MAXIMO = 500;

    private final AuditoriaRepositorio repositorio;
    private final Clock reloj;

    public AuditoriaServicio(final AuditoriaRepositorio repositorio, final Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    public void registrar(final Long usuarioId, final AccionAuditoria accion, final String entidad,
            final Long entidadId, final String detalle) {
        try {
            registrarObligatorio(usuarioId, accion, entidad, entidadId, detalle);
        } catch (DbException e) {
            LOG.warn("No se pudo registrar la auditoría de {}", accion, e);
        }
    }

    public void registrarObligatorio(final Long usuarioId, final AccionAuditoria accion, final String entidad,
            final Long entidadId, final String detalle) {
        repositorio.insertar(usuarioId, accion, entidad, entidadId, detalle, LocalDateTime.now(reloj));
    }

    /** Las líneas más recientes primero. Solo el administrador puede verlas. */
    public List<RegistroAuditoria> listarRecientes(final Sesion sesion, final int limite) {
        sesion.exigir(Permiso.VER_AUDITORIA);
        return repositorio.listarRecientes(Math.max(1, Math.min(limite, LIMITE_MAXIMO)));
    }
}
