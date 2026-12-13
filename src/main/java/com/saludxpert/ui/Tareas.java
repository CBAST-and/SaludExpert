package com.saludxpert.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.concurrent.Task;

/** Ejecuta trabajo pesado (base de datos, hash de contraseñas) fuera del hilo de la interfaz. */
public final class Tareas {

    private Tareas() {
    }

    /** {@code alTerminar} y {@code alFallar} se ejecutan en el hilo de la interfaz. */
    public static <T> void enSegundoPlano(final Supplier<T> trabajo, final Consumer<T> alTerminar,
            final Consumer<Throwable> alFallar) {
        final Task<T> tarea = new Task<>() {
            @Override
            protected T call() {
                return trabajo.get();
            }
        };
        tarea.setOnSucceeded(e -> alTerminar.accept(tarea.getValue()));
        tarea.setOnFailed(e -> alFallar.accept(tarea.getException()));
        final Thread hilo = new Thread(tarea, "saludxpert-tarea");
        hilo.setDaemon(true);
        hilo.start();
    }
}
