package com.saludxpert.dominio;

import java.time.LocalDateTime;

/**
 * Una línea de la auditoría. usuarioId y entidadId pueden ser null (por ejemplo, un
 * intento de acceso con un correo que no existe). El detalle nunca contiene
 * contraseñas ni datos de salud.
 */
public record RegistroAuditoria(
        long id,
        Long usuarioId,
        AccionAuditoria accion,
        String entidad,
        Long entidadId,
        String detalle,
        LocalDateTime creadoEn) {
}
