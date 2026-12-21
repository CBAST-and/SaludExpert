package com.saludxpert.dominio;

/**
 * State of an appointment. A cancelled appointment frees its time slot.
 * The constant names are the values stored in the database.
 */
public enum EstadoCita {
    PENDIENTE("Pendiente"),
    EN_CURSO("En curso"),
    FINALIZADA("Finalizada"),
    CANCELADA("Cancelada");

    private final String etiqueta;

    EstadoCita(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** @return the Spanish label shown to users */
    public String etiqueta() {
        return etiqueta;
    }

    /**
     * Whether the appointment still occupies the doctor's slot.
     *
     * @return true unless the state is {@link #CANCELADA}
     */
    public boolean ocupaFranja() {
        return this != CANCELADA;
    }

    /**
     * Allowed state changes: pending goes to in progress or cancelled, and in
     * progress goes to finished. Finished and cancelled are final.
     *
     * @param destino requested new state
     * @return true if the change is allowed from the current state
     */
    public boolean puedePasarA(final EstadoCita destino) {
        return switch (this) {
            case PENDIENTE -> destino == EN_CURSO || destino == CANCELADA;
            case EN_CURSO -> destino == FINALIZADA;
            case FINALIZADA, CANCELADA -> false;
        };
    }
}
