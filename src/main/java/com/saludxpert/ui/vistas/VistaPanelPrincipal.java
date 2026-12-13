package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.seguridad.Sesion;
import com.saludxpert.ui.Recursos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Marco de la aplicación con la cabecera (logo, centro, usuario y cerrar sesión). Por ahora el contenido es
 * provisional: las pantallas de cada rol se agregan en los siguientes avances.
 */
public final class VistaPanelPrincipal extends BorderPane {

    public VistaPanelPrincipal(final Sesion sesion, final String nombreCentro, final Runnable alCerrarSesion) {
        getStyleClass().add("sx-fondo-aplicacion");

        final ImageView logo = new ImageView(Recursos.imagen("sxp-logom.png"));
        logo.setPreserveRatio(true);
        logo.setFitHeight(40);
        final Label titulo = etiqueta(nombreCentro, "sx-cabecera-titulo");
        final Region elastico = new Region();
        HBox.setHgrow(elastico, Priority.ALWAYS);
        final Label usuario = etiqueta(sesion.correo().valor() + "  ·  " + sesion.rol().etiqueta(), "sx-cabecera-usuario");
        final Button cerrar = new Button("Cerrar sesión");
        cerrar.getStyleClass().add("sx-boton-blanco");
        cerrar.setOnAction(e -> alCerrarSesion.run());

        final HBox cabecera = new HBox(14, logo, titulo, elastico, usuario, cerrar);
        cabecera.getStyleClass().add("sx-cabecera");
        cabecera.setAlignment(Pos.CENTER_LEFT);
        cabecera.setPadding(new Insets(12, 24, 12, 24));
        setTop(cabecera);

        final Label bienvenida = etiqueta("Bienvenido a SaludXpert", "sx-bienvenida");
        final Label detalle = etiqueta("Entraste como " + sesion.rol().etiqueta().toLowerCase(java.util.Locale.ROOT)
                + ". Las pantallas de este rol se construyen en los siguientes avances.", "sx-subtitulo");
        final VBox centro = new VBox(10, bienvenida, detalle);
        centro.setAlignment(Pos.CENTER);
        centro.setMaxWidth(640);
        setCenter(centro);
    }
}
