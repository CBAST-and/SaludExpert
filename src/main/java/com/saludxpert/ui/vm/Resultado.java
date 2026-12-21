package com.saludxpert.ui.vm;

/**
 * Outcome of a UI action: success with a value, or failure with a message ready
 * to show.
 *
 * @param <T> type of the value on success
 */
public sealed interface Resultado<T> permits Resultado.Exito, Resultado.Fallo {

    /**
     * Successful outcome.
     *
     * @param valor the produced value
     * @param <T>   value type
     */
    record Exito<T>(T valor) implements Resultado<T> {
    }

    /**
     * Failed outcome.
     *
     * @param mensaje user-facing message
     * @param <T>     value type that would have been produced
     */
    record Fallo<T>(String mensaje) implements Resultado<T> {
    }

    /**
     * @param valor the produced value
     * @param <T>   value type
     * @return a success result
     */
    static <T> Resultado<T> exito(final T valor) {
        return new Exito<>(valor);
    }

    /**
     * @param mensaje user-facing message
     * @param <T>     value type
     * @return a failure result
     */
    static <T> Resultado<T> fallo(final String mensaje) {
        return new Fallo<>(mensaje);
    }
}
