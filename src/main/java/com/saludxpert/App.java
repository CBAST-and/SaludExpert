package com.saludxpert;

import com.saludxpert.ui.Navegador;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * JavaFX entry point. It delegates to {@link Navegador}, which shows the loading
 * screen and drives the whole screen flow (loading, error, first run, login,
 * registration, main panel).
 */
public final class App extends Application {

    /**
     * @param stage primary stage provided by JavaFX (unused: the navigator opens its own windows)
     */
    @Override
    public void start(final Stage stage) {
        new Navegador().iniciar();
    }
}
