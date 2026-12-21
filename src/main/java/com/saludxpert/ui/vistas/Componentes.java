package com.saludxpert.ui.vistas;

import com.saludxpert.ui.Recursos;
import java.util.Locale;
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
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Reusable interface pieces with SaludXpert's original look. */
public final class Componentes {

    private Componentes() {
    }

    /**
     * @param texto   label text
     * @param claseCss style class applied
     * @return a styled label
     */
    public static Label etiqueta(final String texto, final String claseCss) {
        final Label etiqueta = new Label(texto);
        etiqueta.getStyleClass().add(claseCss);
        // Labels never elide: in narrow containers they wrap instead of showing "...",
        // and they keep their wrapped height (parent layouts cannot squeeze them).
        etiqueta.setWrapText(true);
        etiqueta.setMaxWidth(Double.MAX_VALUE);
        etiqueta.setMinHeight(Region.USE_PREF_SIZE);
        return etiqueta;
    }

    /**
     * @param texto button text
     * @return a full-width primary (default) button
     */
    public static Button botonPrimario(final String texto) {
        final Button boton = new Button(texto);
        boton.getStyleClass().add("sx-boton-primario");
        boton.setMaxWidth(Double.MAX_VALUE);
        boton.setDefaultButton(true);
        return boton;
    }

    /**
     * @param texto button text
     * @return a secondary button
     */
    public static Button botonSecundario(final String texto) {
        final Button boton = new Button(texto);
        boton.getStyleClass().add("sx-boton-secundario");
        return boton;
    }

    /**
     * @param texto button text
     * @return a destructive-outline button (red border and text)
     */
    public static Button botonPeligro(final String texto) {
        final Button boton = new Button(texto);
        boton.getStyleClass().add("sx-boton-peligro");
        return boton;
    }

    /**
     * Stacks an uppercase micro-label above a control.
     *
     * @param titulo label text (shown in uppercase)
     * @param campo  the control
     * @return the labeled field
     */
    public static VBox etiquetado(final String titulo, final Node campo) {
        final VBox caja = new VBox(4, etiqueta(titulo.toUpperCase(Locale.ROOT), "sx-campo-etiqueta"), campo);
        HBox.setHgrow(caja, Priority.ALWAYS);
        VBox.setVgrow(caja, Priority.NEVER);
        return caja;
    }

    /**
     * @param titulo      card title
     * @param descripcion optional subtitle (may be null)
     * @param contenido   what goes inside the card
     * @return a white card with a border and a title
     */
    public static VBox tarjeta(final String titulo, final String descripcion, final Node... contenido) {
        final VBox tarjeta = new VBox(12);
        tarjeta.getStyleClass().add("sx-card");
        tarjeta.getChildren().add(etiqueta(titulo, "sx-card-titulo"));
        if (descripcion != null) {
            tarjeta.getChildren().add(etiqueta(descripcion, "sx-subtitulo"));
        }
        tarjeta.getChildren().addAll(contenido);
        return tarjeta;
    }

    /**
     * @param texto link text
     * @return a button styled as a link
     */
    public static Button enlace(final String texto) {
        final Button boton = new Button(texto);
        boton.getStyleClass().add("sx-enlace");
        return boton;
    }

    /**
     * "X" button to close a borderless window.
     *
     * @param accion what to run when clicked
     * @return the close button (its icon inverts on hover)
     */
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

    /**
     * Text field with an icon on the left and an underline highlighted on focus.
     *
     * @param icono  icon file name inside the images folder
     * @param entrada the input control
     * @return the container row
     */
    public static HBox campo(final String icono, final TextInputControl entrada) {
        entrada.getStyleClass().add("sx-campo");
        HBox.setHgrow(entrada, Priority.ALWAYS);
        final HBox contenedor = new HBox(8, Recursos.icono(icono, 22), entrada);
        contenedor.setAlignment(Pos.CENTER_LEFT);
        contenedor.getStyleClass().add("sx-campo-contenedor");
        return contenedor;
    }

    /**
     * Text field without an icon, with the same underline as {@link #campo}.
     *
     * @param entrada the input control
     * @return the container row
     */
    public static HBox campoSinIcono(final TextInputControl entrada) {
        entrada.getStyleClass().add("sx-campo");
        HBox.setHgrow(entrada, Priority.ALWAYS);
        final HBox contenedor = new HBox(entrada);
        contenedor.setAlignment(Pos.CENTER_LEFT);
        contenedor.getStyleClass().add("sx-campo-contenedor");
        return contenedor;
    }

    /**
     * @param indicacion prompt text
     * @return a password field with a show/hide toggle
     */
    public static ContrasenaCampo campoContrasena(final String indicacion) {
        return new ContrasenaCampo(indicacion);
    }

    /**
     * Makes dragging this node move the window (for borderless windows).
     *
     * @param nodo the drag handle
     */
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

    /**
     * @param alto fixed height in pixels
     * @return an empty spacer of that height
     */
    public static Region espacio(final double alto) {
        final Region region = new Region();
        region.setMinHeight(alto);
        region.setPrefHeight(alto);
        return region;
    }

    /**
     * @param arriba vertical padding
     * @param lados  horizontal padding
     * @return symmetric insets
     */
    public static Insets relleno(final double arriba, final double lados) {
        return new Insets(arriba, lados, arriba, lados);
    }

    /** Password field with a lock icon and a show/hide toggle. */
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

        /** Swaps between the masked and the visible field, keeping the text in sync. */
        private void alternar() {
            final boolean mostrar = !visible.isVisible();
            visible.setVisible(mostrar);
            visible.setManaged(mostrar);
            oculto.setVisible(!mostrar);
            oculto.setManaged(!mostrar);
            ojo.setGraphic(Recursos.icono(mostrar ? "hidden-24.png" : "eye-24.png", 20));
            (mostrar ? visible : oculto).requestFocus();
        }

        /**
         * The typed text, whichever mode is being shown.
         *
         * @return the text property shared by the masked and the visible field
         */
        public javafx.beans.property.StringProperty texto() {
            return oculto.textProperty();
        }

        /** Gives the keyboard focus to whichever field is currently shown. */
        public void enfocar() {
            (visible.isVisible() ? visible : oculto).requestFocus();
        }
    }
}
