package com.saludxpert.dominio;

/**
 * Actions recorded in the audit trail. They are persisted by {@link #name()} in
 * {@code auditoria.accion}, so constant names must stay stable once written to a
 * real database; the human-readable text lives in {@link #etiqueta()}.
 */
public enum AccionAuditoria {
    INICIO_SESION("Inicio de sesión"),
    INICIO_SESION_FALLIDO("Inicio de sesión fallido"),
    CAMBIO_PASSWORD("Cambio de contraseña"),
    RESTABLECER_PASSWORD("Restablecer contraseña"),
    CREAR_CUENTA("Creación de cuenta"),
    CREAR_PRIMER_ADMIN("Primer administrador"),
    ACTIVAR_CUENTA("Reactivación de cuenta"),
    DESACTIVAR_CUENTA("Desactivación de cuenta"),
    CONSULTA_FICHA_CLINICA("Consulta de ficha clínica"),
    AGENDAR_CITA("Cita agendada"),
    CANCELAR_CITA("Cita cancelada"),
    REPROGRAMAR_CITA("Cita movida"),
    REGISTRAR_CONSULTA("Consulta registrada"),
    LISTA_ESPERA_AGREGAR("Lista de espera: alta"),
    LISTA_ESPERA_QUITAR("Lista de espera: baja"),
    CAMBIO_CONFIGURACION_CENTRO("Configuración del centro"),
    CAMBIO_HORARIO_CENTRO("Horario del centro"),
    CAMBIO_HORARIO_DOCTOR("Horario del doctor"),
    CAMBIO_DIAS_CERRADOS("Días cerrados"),
    CAMBIO_ESPECIALIDADES("Especialidades"),
    EDITAR_PERSONAL("Edición de personal"),
    EDITAR_PERFIL("Edición de perfil");

    private final String etiqueta;

    AccionAuditoria(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** @return short Spanish description for the interface */
    public String etiqueta() {
        return etiqueta;
    }
}
