package com.saludxpert.ui.vistas;

import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.Resultado;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Runs a view-model action off the UI thread and routes the outcome to the screen. */
final class Acciones {

    private Acciones() {
    }

    /**
     * Runs {@code accion} in the background. On success {@code alExito} receives
     * the value; on failure {@code alFallar} receives a message ready to show
     * (unexpected exceptions are never shown verbatim).
     *
     * @param <T>      value produced on success
     * @param accion   action to run (typically a view-model method)
     * @param alExito  callback on the UI thread with the produced value
     * @param alFallar callback on the UI thread with the user-facing message
     */
    static <T> void ejecutar(final Supplier<Resultado<T>> accion, final Consumer<T> alExito,
            final Consumer<String> alFallar) {
        Tareas.enSegundoPlano(accion, resultado -> {
            if (resultado instanceof Resultado.Exito<?> exito) {
                @SuppressWarnings("unchecked")
                final T valor = (T) exito.valor();
                alExito.accept(valor);
            } else if (resultado instanceof Resultado.Fallo<?> fallo) {
                alFallar.accept(fallo.mensaje());
            }
        }, causa -> alFallar.accept("Ocurrió un error inesperado. Intenta de nuevo."));
    }
}
