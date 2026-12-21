package com.saludxpert.dominio;

import java.time.LocalDateTime;

/**
 * One audit-trail line. {@code usuarioId}, {@code usuarioCorreo} and
 * {@code entidadId} may be null (for example, a login attempt with an email that
 * does not exist). The detail never contains passwords or health data.
 *
 * @param id            database id (the trail is append-only)
 * @param usuarioId     account that performed the action, or null
 * @param usuarioCorreo email of that account for display, or null
 * @param accion        what was done
 * @param entidad       affected table or concept
 * @param entidadId     id of the affected row, or null
 * @param detalle       free-text detail without sensitive data, or null
 * @param creadoEn      when it happened
 */
public record RegistroAuditoria(
        long id,
        Long usuarioId,
        String usuarioCorreo,
        AccionAuditoria accion,
        String entidad,
        Long entidadId,
        String detalle,
        LocalDateTime creadoEn) {
}
