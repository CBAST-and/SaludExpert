package com.saludxpert.ui.vm;

/** Resultado de una acción de la interfaz: salió bien con un valor, o falló con un mensaje listo para mostrar. */
public sealed interface Resultado<T> permits Resultado.Exito, Resultado.Fallo {

    record Exito<T>(T valor) implements Resultado<T> {
    }

    record Fallo<T>(String mensaje) implements Resultado<T> {
    }

    static <T> Resultado<T> exito(final T valor) {
        return new Exito<>(valor);
    }

    static <T> Resultado<T> fallo(final String mensaje) {
        return new Fallo<>(mensaje);
    }
}
