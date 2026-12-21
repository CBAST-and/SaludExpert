package com.saludxpert.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.concurrent.Task;

/** Runs heavy work (database, password hashing) off the UI thread. */
public final class Tareas {

    private Tareas() {
    }

    /**
     * Runs work in a background daemon thread. The callbacks run on the UI thread.
     *
     * @param <T>        result type
     * @param trabajo    the work to run
     * @param alTerminar called with the result on success (UI thread)
     * @param alFallar   called with the failure cause (UI thread)
     */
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
