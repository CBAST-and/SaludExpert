package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.seguridad.Sesion;
import com.saludxpert.ui.Recursos;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Application frame: header (logo, center, user, logout), a side navigation
 * with one entry per section the role can use, and a content area. It also logs
 * the session out after {@link #INACTIVIDAD_MAXIMA} without user input.
 */
public final class VistaPanelPrincipal extends BorderPane {

    /** Inactivity after which the session is closed. */
    public static final Duration INACTIVIDAD_MAXIMA = Duration.minutes(15);

    private final VBox contenido = new VBox(16);
    private final PauseTransition inactividad = new PauseTransition(INACTIVIDAD_MAXIMA);
    private final List<Seccion> secciones;

    /**
     * @param sesion         current session (shown in the header)
     * @param nombreCentro   center name for the header
     * @param secciones      sections available to the role; an empty list shows a welcome placeholder
     * @param alCerrarSesion what to run on logout or when the inactivity timer expires
     */
    public VistaPanelPrincipal(final Sesion sesion, final String nombreCentro, final List<Seccion> secciones,
            final Runnable alCerrarSesion) {
        this.secciones = List.copyOf(secciones);
        getStyleClass().add("sx-fondo-aplicacion");
        setTop(cabecera(sesion, nombreCentro, alCerrarSesion));
        if (!this.secciones.isEmpty()) {
            setLeft(navegacion());
        }
        contenido.setPadding(new Insets(24, 32, 24, 32));
        final ScrollPane desplazamiento = new ScrollPane(contenido);
        desplazamiento.setFitToWidth(true);
        desplazamiento.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazamiento.getStyleClass().add("sx-scroll");
        setCenter(desplazamiento);

        inactividad.setOnFinished(e -> alCerrarSesion.run());
        sceneProperty().addListener((obs, antes, escena) -> {
            if (escena != null) {
                escena.addEventFilter(MouseEvent.ANY, e -> reiniciarInactividad());
                escena.addEventFilter(KeyEvent.ANY, e -> reiniciarInactividad());
                reiniciarInactividad();
            }
        });

        abrir(this.secciones.isEmpty() ? null : this.secciones.get(0));
    }

    private HBox cabecera(final Sesion sesion, final String nombreCentro, final Runnable alCerrarSesion) {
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
        return cabecera;
    }

    private VBox navegacion() {
        final VBox navegacion = new VBox(8);
        navegacion.setPadding(new Insets(24, 12, 24, 24));
        navegacion.setMinWidth(190);
        for (final Seccion seccion : secciones) {
            final Button boton = new Button(seccion.titulo());
            boton.getStyleClass().add("sx-boton-secundario");
            boton.setMaxWidth(Double.MAX_VALUE);
            boton.setAlignment(Pos.CENTER_LEFT);
            boton.setOnAction(e -> abrir(seccion));
            navegacion.getChildren().add(boton);
        }
        return navegacion;
    }

    private void reiniciarInactividad() {
        inactividad.playFromStart();
    }

    private void abrir(final Seccion seccion) {
        if (seccion == null) {
            contenido.getChildren().setAll(bienvenida());
            return;
        }
        try {
            contenido.getChildren().setAll(seccion.contenido().get());
        } catch (RuntimeException e) {
            // A section that cannot even be built must not close the application.
            contenido.getChildren().setAll(etiqueta("No se pudo abrir la sección: " + e.getMessage(), "sx-error"));
        }
    }

    private Node bienvenida() {
        final Label bienvenida = etiqueta("Bienvenido a SaludXpert", "sx-bienvenida");
        final Label detalle = etiqueta("Tu sesión está activa. Las pantallas de este rol se construyen en los "
                + "siguientes avances.", "sx-subtitulo");
        final VBox centro = new VBox(10, bienvenida, detalle);
        centro.setAlignment(Pos.CENTER);
        centro.setMaxWidth(640);
        return centro;
    }
}
