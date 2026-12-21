package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.ui.Recursos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.Label;

/** Left panel with the gradient, name, tagline and illustration, shared by the entry screens. */
public final class PanelMarca extends StackPane {

    /** Fixed panel width in pixels. */
    public static final double ANCHO = 430;
    /** Fixed panel height in pixels. */
    public static final double ALTO = 670;

    /**
     * @param titulo  main headline
     * @param detalle supporting sentence
     */
    public PanelMarca(final String titulo, final String detalle) {
        getStyleClass().add("sx-degradado");
        // The height shrinks with small screens; the width stays the design width.
        setMinSize(ANCHO, 0);
        setPrefSize(ANCHO, ALTO);
        setMaxSize(ANCHO, Double.MAX_VALUE);

        final Label logo = etiqueta("SaludXpert", "sx-logo-texto");
        final Label eslogan = etiqueta("Citas rápidas, salud eficiente.", "sx-eslogan");
        final Label tituloLema = etiqueta(titulo, "sx-lema-grande");
        final Label detalleLema = etiqueta(detalle, "sx-lema");
        tituloLema.setMaxWidth(ANCHO - 64);
        detalleLema.setMaxWidth(ANCHO - 64);

        final VBox texto = new VBox(6, logo, eslogan, Componentes.espacio(36), tituloLema, detalleLema);
        texto.setAlignment(Pos.TOP_LEFT);
        texto.setPadding(new Insets(56, 32, 0, 32));
        StackPane.setAlignment(texto, Pos.TOP_LEFT);

        final ImageView doctores = new ImageView(Recursos.imagen("doctoresprueb.png"));
        doctores.setPreserveRatio(true);
        doctores.setFitWidth(ANCHO - 24);
        doctores.setSmooth(true);
        StackPane.setAlignment(doctores, Pos.BOTTOM_CENTER);
        StackPane.setMargin(doctores, new Insets(0, 0, 36, 0));

        getChildren().addAll(texto, doctores);
    }
}
