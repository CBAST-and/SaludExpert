package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.seguridad.Sesion;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Application frame: a white sidebar with the brand and one entry per section
 * the role can use, a slim top bar with the breadcrumb, the user and logout, and
 * a scrollable content area. It also logs the session out after
 * {@link #INACTIVIDAD_MAXIMA} without user input.
 */
public final class VistaPanelPrincipal extends BorderPane {

    /** Inactivity after which the session is closed. */
    public static final Duration INACTIVIDAD_MAXIMA = Duration.minutes(15);

    private final VBox contenido = new VBox(16);
    private final PauseTransition inactividad = new PauseTransition(INACTIVIDAD_MAXIMA);
    private final List<Seccion> secciones;
    private final Map<Seccion, Button> botones = new LinkedHashMap<>();
    private final Label migaActual = etiqueta("", "sx-migas-actual");

    /**
     * @param sesion         current session (shown in the top bar)
     * @param nombreCentro   center name for the breadcrumb
     * @param secciones      sections available to the role; an empty list shows a welcome placeholder
     * @param alCerrarSesion what to run on logout or when the inactivity timer expires
     */
    public VistaPanelPrincipal(final Sesion sesion, final String nombreCentro, final List<Seccion> secciones,
            final Runnable alCerrarSesion) {
        this.secciones = List.copyOf(secciones);
        getStyleClass().add("sx-app");
        if (!this.secciones.isEmpty()) {
            setLeft(navegacion());
        }
        final BorderPane marco = new BorderPane();
        marco.setTop(cabecera(sesion, nombreCentro, alCerrarSesion));
        contenido.getStyleClass().add("sx-contenido");
        contenido.setMaxWidth(1040);
        final VBox contenedor = new VBox(contenido);
        contenedor.setAlignment(Pos.TOP_CENTER);
        contenedor.setPadding(new Insets(24, 32, 32, 32));
        final ScrollPane desplazamiento = new ScrollPane(contenedor);
        desplazamiento.setFitToWidth(true);
        desplazamiento.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazamiento.getStyleClass().add("sx-scroll");
        marco.setCenter(desplazamiento);
        setCenter(marco);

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
        final HBox migas = new HBox(6, etiqueta(nombreCentro, "sx-migas"), etiqueta("/", "sx-migas"), migaActual);
        migas.setAlignment(Pos.CENTER_LEFT);
        final Region elastico = new Region();
        HBox.setHgrow(elastico, Priority.ALWAYS);
        final Label usuario = etiqueta(sesion.correo().valor() + " · " + sesion.rol().etiqueta(),
                "sx-topbar-usuario");
        final Button cerrar = new Button("Cerrar sesión");
        cerrar.getStyleClass().add("sx-boton-contorno");
        cerrar.setOnAction(e -> alCerrarSesion.run());

        final HBox cabecera = new HBox(14, migas, elastico, usuario, cerrar);
        cabecera.getStyleClass().add("sx-topbar");
        cabecera.setAlignment(Pos.CENTER_LEFT);
        return cabecera;
    }

    /** White sidebar: one geometric brand mark, the name and the section buttons. */
    private VBox navegacion() {
        final VBox navegacion = new VBox(4);
        navegacion.getStyleClass().add("sx-sidebar");
        navegacion.setPadding(new Insets(20, 16, 20, 16));

        final HBox marca = new HBox(10, marca(), etiqueta("SaludXpert", "sx-sidebar-marca"));
        marca.setAlignment(Pos.CENTER_LEFT);
        marca.setPadding(new Insets(0, 8, 18, 8));

        final VBox botonesDeSeccion = new VBox(4);
        for (final Seccion seccion : secciones) {
            final Button boton = new Button(seccion.titulo());
            boton.getStyleClass().add("sx-nav-boton");
            boton.setMaxWidth(Double.MAX_VALUE);
            boton.setOnAction(e -> abrir(seccion));
            this.botones.put(seccion, boton);
            botonesDeSeccion.getChildren().add(boton);
        }

        final Region elastico = new Region();
        VBox.setVgrow(elastico, Priority.ALWAYS);
        navegacion.getChildren().addAll(marca, botonesDeSeccion, elastico);
        return navegacion;
    }

    /** One clean geometric mark: a blue rounded square with a white cross. */
    private static Node marca() {
        final StackPane cuadrado = new StackPane(etiqueta("+", "sx-marca-mas"));
        cuadrado.getStyleClass().add("sx-marca-geometrica");
        return cuadrado;
    }

    private void reiniciarInactividad() {
        inactividad.playFromStart();
    }

    private void abrir(final Seccion seccion) {
        botones.forEach((s, boton) -> boton.getStyleClass().setAll(s == seccion
                ? "sx-nav-boton-activo" : "sx-nav-boton"));
        migaActual.setText(seccion == null ? "" : seccion.titulo());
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
        final VBox centro = new VBox(10,
                etiqueta("Bienvenido a SaludXpert", "sx-bienvenida"),
                etiqueta("Tu sesión está activa. Elige una sección en el menú lateral.", "sx-subtitulo"));
        centro.setAlignment(Pos.CENTER);
        centro.setMaxWidth(640);
        return centro;
    }
}
