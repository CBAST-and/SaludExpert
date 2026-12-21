package com.saludxpert.ui;

import java.net.URL;
import java.util.List;
import java.util.Objects;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** Access to packaged resources (images and style sheets). */
public final class Recursos {

    private static final String BASE = "/com/saludxpert/";

    private Recursos() {
    }

    /**
     * @param ruta path relative to {@code /com/saludxpert/}
     * @return the resource URL
     * @throws NullPointerException if the resource does not exist
     */
    public static URL url(final String ruta) {
        return Objects.requireNonNull(Recursos.class.getResource(BASE + ruta), "Recurso no encontrado: " + ruta);
    }

    /**
     * @param nombre file name inside the images folder
     * @return the loaded image
     */
    public static Image imagen(final String nombre) {
        return new Image(url("images/" + nombre).toExternalForm());
    }

    /**
     * A square icon from the images folder, already scaled.
     *
     * @param nombre file name inside the images folder
     * @param lado   side length in pixels
     * @return the scaled, smooth image view
     */
    public static ImageView icono(final String nombre, final double lado) {
        final ImageView vista = new ImageView(imagen(nombre));
        vista.setFitWidth(lado);
        vista.setFitHeight(lado);
        vista.setPreserveRatio(true);
        vista.setSmooth(true);
        return vista;
    }

    /** @return the style sheets applied to every scene, in order */
    public static List<String> hojasDeEstilo() {
        return List.of(url("css/tokens.css").toExternalForm(), url("css/theme.css").toExternalForm());
    }
}
