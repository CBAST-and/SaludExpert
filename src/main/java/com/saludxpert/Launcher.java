package com.saludxpert;

import javafx.application.Application;

/**
 * Punto de entrada que no extiende {@link Application}.
 * Es necesario para poder ejecutar la aplicación desde un JAR sobre el
 * classpath (y para jpackage) sin errores de módulos de JavaFX.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(final String[] args) {
        Application.launch(App.class, args);
    }
}
