package com.saludxpert.ui;

import java.net.URL;
import java.util.List;
import java.util.Objects;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** Acceso a los recursos empaquetados (imágenes y hojas de estilo). */
public final class Recursos {

    private static final String BASE = "/com/saludxpert/";

    private Recursos() {
    }

    public static URL url(final String ruta) {
        return Objects.requireNonNull(Recursos.class.getResource(BASE + ruta), "Recurso no encontrado: " + ruta);
    }

    public static Image imagen(final String nombre) {
        return new Image(url("images/" + nombre).toExternalForm());
    }

    /** Un ícono cuadrado de la carpeta de imágenes, ya escalado. */
    public static ImageView icono(final String nombre, final double lado) {
        final ImageView vista = new ImageView(imagen(nombre));
        vista.setFitWidth(lado);
        vista.setFitHeight(lado);
        vista.setPreserveRatio(true);
        vista.setSmooth(true);
        return vista;
    }

    /** Hojas de estilo que se aplican a toda escena, en orden. */
    public static List<String> hojasDeEstilo() {
        return List.of(url("css/tokens.css").toExternalForm(), url("css/theme.css").toExternalForm());
    }
}
