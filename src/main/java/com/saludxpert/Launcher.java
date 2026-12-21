package com.saludxpert;

import javafx.application.Application;

/**
 * Entry point that does not extend {@link Application}. It is needed to run the
 * application from a JAR on the classpath (and for jpackage) without JavaFX
 * module errors.
 */
public final class Launcher {

    private Launcher() {
    }

    /**
     * @param args command-line arguments, forwarded to JavaFX
     */
    public static void main(final String[] args) {
        Application.launch(App.class, args);
    }
}
