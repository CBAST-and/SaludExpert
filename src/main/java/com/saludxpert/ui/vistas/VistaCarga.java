package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Loading screen with the gradient, name, tagline, a progress bar and progress messages. */
public final class VistaCarga extends StackPane {

    /** Fixed width in pixels. */
    public static final double ANCHO = 730;
    /** Fixed height in pixels. */
    public static final double ALTO = 500;

    private final ProgressBar barra = new ProgressBar(0);
    private final Label mensaje = etiqueta("Iniciando…", "sx-texto-blanco");
    private final Label porcentaje = etiqueta("0 %", "sx-texto-blanco");

    /** Builds the screen in its initial state. */
    public VistaCarga() {
        getStyleClass().add("sx-degradado");
        setMinSize(ANCHO, ALTO);
        setPrefSize(ANCHO, ALTO);

        final Label titulo = etiqueta("SaludXpert", "sx-logo-gigante");
        final Label eslogan = etiqueta("Citas rápidas, salud eficiente.", "sx-eslogan-grande");

        barra.getStyleClass().add("sx-progreso");
        barra.setPrefWidth(520);
        barra.setPrefHeight(14);

        final VBox pie = new VBox(8, barra, mensaje, porcentaje);
        pie.setAlignment(Pos.CENTER);
        pie.setMaxWidth(520);

        final VBox contenido = new VBox(6, titulo, eslogan, Componentes.espacio(56), pie);
        contenido.setAlignment(Pos.CENTER);
        contenido.setPadding(new Insets(0, 24, 0, 24));
        getChildren().add(contenido);
    }

    /**
     * Binds the bar and messages to a running task.
     *
     * @param progreso progress between 0 and 1
     * @param texto    status message
     */
    public void enlazar(final ReadOnlyDoubleProperty progreso, final ReadOnlyStringProperty texto) {
        barra.progressProperty().bind(progreso);
        mensaje.textProperty().bind(texto);
        porcentaje.textProperty().bind(progreso.multiply(100).asString("%.0f %%"));
    }

    /**
     * For previews: sets a fixed state without a task.
     *
     * @param fraccion progress between 0 and 1
     * @param texto    status message
     */
    public void fijar(final double fraccion, final String texto) {
        barra.setProgress(fraccion);
        mensaje.setText(texto);
        porcentaje.setText(String.format("%.0f %%", fraccion * 100));
    }
}
