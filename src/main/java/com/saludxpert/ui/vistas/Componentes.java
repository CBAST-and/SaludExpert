package com.saludxpert.ui.vistas;

import com.saludxpert.ui.Recursos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

/** Piezas reutilizables de la interfaz, con el aspecto original de SaludXpert. */
public final class Componentes {

    private Componentes() {
    }

    public static Label etiqueta(final String texto, final String claseCss) {
        final Label etiqueta = new Label(texto);
        etiqueta.getStyleClass().add(claseCss);
        return etiqueta;
    }

    public static Button botonPrimario(final String texto) {
        final Button boton = new Button(texto);
        boton.getStyleClass().add("sx-boton-primario");
        boton.setMaxWidth(Double.MAX_VALUE);
        boton.setDefaultButton(true);
        return boton;
    }

    public static Button botonSecundario(final String texto) {
        final Button boton = new Button(texto);
        boton.getStyleClass().add("sx-boton-secundario");
        return boton;
    }

    public static Button enlace(final String texto) {
        final Button boton = new Button(texto);
        boton.getStyleClass().add("sx-enlace");
        return boton;
    }

    /** Botón "X" para cerrar una ventana sin bordes. */
    public static Button botonCerrar(final Runnable accion) {
        final Button boton = new Button();
        boton.setGraphic(Recursos.icono("salirnegro.png", 18));
        boton.getStyleClass().add("sx-cerrar");
        boton.setFocusTraversable(false);
        boton.setOnAction(e -> accion.run());
        boton.hoverProperty().addListener((obs, antes, ahora) ->
                boton.setGraphic(Recursos.icono(ahora ? "salirblanco.png" : "salirnegro.png", 18)));
        return boton;
    }

    /** Un campo de texto con su ícono a la izquierda y una línea inferior que se resalta al enfocarlo. */
    public static HBox campo(final String icono, final TextInputControl entrada) {
        entrada.getStyleClass().add("sx-campo");
        HBox.setHgrow(entrada, Priority.ALWAYS);
        final HBox contenedor = new HBox(8, Recursos.icono(icono, 22), entrada);
        contenedor.setAlignment(Pos.CENTER_LEFT);
        contenedor.getStyleClass().add("sx-campo-contenedor");
        return contenedor;
    }

    /** Un campo de texto sin ícono, con la misma línea inferior que {@link #campo}. */
    public static HBox campoSinIcono(final TextInputControl entrada) {
        entrada.getStyleClass().add("sx-campo");
        HBox.setHgrow(entrada, Priority.ALWAYS);
        final HBox contenedor = new HBox(entrada);
        contenedor.setAlignment(Pos.CENTER_LEFT);
        contenedor.getStyleClass().add("sx-campo-contenedor");
        return contenedor;
    }

    /** Un campo de contraseña con el ojito para mostrar u ocultar lo escrito. */
    public static ContrasenaCampo campoContrasena(final String indicacion) {
        return new ContrasenaCampo(indicacion);
    }

    /** Hace que arrastrar este nodo mueva la ventana (para ventanas sin bordes). */
    public static void hacerArrastrable(final Node nodo) {
        final double[] desfase = new double[2];
        nodo.setOnMousePressed(e -> {
            final Window ventana = nodo.getScene().getWindow();
            desfase[0] = ventana.getX() - e.getScreenX();
            desfase[1] = ventana.getY() - e.getScreenY();
        });
        nodo.setOnMouseDragged(e -> {
            final Window ventana = nodo.getScene().getWindow();
            ventana.setX(e.getScreenX() + desfase[0]);
            ventana.setY(e.getScreenY() + desfase[1]);
        });
    }

    public static Region espacio(final double alto) {
        final Region region = new Region();
        region.setMinHeight(alto);
        region.setPrefHeight(alto);
        return region;
    }

    public static Insets relleno(final double arriba, final double lados) {
        return new Insets(arriba, lados, arriba, lados);
    }

    /** Campo de contraseña con ícono de candado y ojito. */
    public static final class ContrasenaCampo extends HBox {

        private final PasswordField oculto = new PasswordField();
        private final TextField visible = new TextField();
        private final Button ojo = new Button();

        ContrasenaCampo(final String indicacion) {
            oculto.setPromptText(indicacion);
            visible.setPromptText(indicacion);
            visible.textProperty().bindBidirectional(oculto.textProperty());
            visible.setVisible(false);
            visible.setManaged(false);
            oculto.getStyleClass().add("sx-campo");
            visible.getStyleClass().add("sx-campo");

            final StackPane pila = new StackPane(oculto, visible);
            HBox.setHgrow(pila, Priority.ALWAYS);

            ojo.setGraphic(Recursos.icono("eye-24.png", 20));
            ojo.getStyleClass().add("sx-ojo");
            ojo.setFocusTraversable(false);
            ojo.setOnAction(e -> alternar());

            setSpacing(8);
            setAlignment(Pos.CENTER_LEFT);
            getStyleClass().add("sx-campo-contenedor");
            getChildren().addAll(Recursos.icono("password.png", 22), pila, ojo);
        }

        private void alternar() {
            final boolean mostrar = !visible.isVisible();
            visible.setVisible(mostrar);
            visible.setManaged(mostrar);
            oculto.setVisible(!mostrar);
            oculto.setManaged(!mostrar);
            ojo.setGraphic(Recursos.icono(mostrar ? "hidden-24.png" : "eye-24.png", 20));
            (mostrar ? visible : oculto).requestFocus();
        }

        /** El texto escrito, sea cual sea el modo en que se está mostrando. */
        public PasswordField campo() {
            return oculto;
        }
    }
}
