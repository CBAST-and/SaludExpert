package com.saludxpert.dominio;

/** Estado de una cita. Una cita cancelada libera la franja horaria. */
public enum EstadoCita {
    PENDIENTE("Pendiente"),
    EN_CURSO("En curso"),
    FINALIZADA("Finalizada"),
    CANCELADA("Cancelada");

    private final String etiqueta;

    EstadoCita(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Las citas activas son las que ocupan la franja del doctor. */
    public boolean ocupaFranja() {
        return this != CANCELADA;
    }

    /**
     * Cambios de estado permitidos: pendiente pasa a en curso o a cancelada, y en curso pasa a
     * finalizada. Finalizada y cancelada son definitivas.
     */
    public boolean puedePasarA(final EstadoCita destino) {
        return switch (this) {
            case PENDIENTE -> destino == EN_CURSO || destino == CANCELADA;
            case EN_CURSO -> destino == FINALIZADA;
            case FINALIZADA, CANCELADA -> false;
        };
    }
}
