package com.saludxpert.ui.vistas;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Base for the two-half entry screens (brand panel on the left, white form on
 * the right): it draws the frame, the close button and the message area, so
 * each screen only adds its fields.
 */
abstract class FormularioDeEntrada extends HBox {

    protected final Label error = Componentes.etiqueta("", "sx-error");
    protected final Label aviso = Componentes.etiqueta("", "sx-aviso");
    protected final VBox formulario = new VBox(14);

    /**
     * @param marca  left brand panel
     * @param alSalir what to run when the close button is pressed
     */
    FormularioDeEntrada(final PanelMarca marca, final Runnable alSalir) {
        // Empty messages collapse instead of leaving a gap.
        error.visibleProperty().bind(Bindings.isNotEmpty(error.textProperty()));
        error.managedProperty().bind(error.visibleProperty());
        aviso.visibleProperty().bind(Bindings.isNotEmpty(aviso.textProperty()));
        aviso.managedProperty().bind(aviso.visibleProperty());

        final Button cerrar = Componentes.botonCerrar(alSalir);
        final HBox barra = new HBox(cerrar);
        barra.setAlignment(Pos.CENTER_RIGHT);

        formulario.setAlignment(Pos.TOP_LEFT);
        VBox.setVgrow(formulario, Priority.ALWAYS);

        final VBox derecha = new VBox(barra, formulario);
        derecha.getStyleClass().add("sx-panel-blanco");
        derecha.setPadding(new Insets(14, 56, 30, 56));
        HBox.setHgrow(derecha, Priority.ALWAYS);
        derecha.setMinWidth(PanelMarca.ANCHO);
        derecha.setPrefWidth(PanelMarca.ANCHO);

        // Borderless window: dragging the brand panel or the top bar moves it.
        Componentes.hacerArrastrable(marca);
        Componentes.hacerArrastrable(barra);
        // The height is not forced: on small or scaled screens the window shrinks and the
        // long forms scroll inside.
        setMinSize(PanelMarca.ANCHO * 2, 0);
        setPrefSize(PanelMarca.ANCHO * 2, PanelMarca.ALTO);
        getChildren().addAll(marca, derecha);
    }

    /**
     * Shows an error message (empty hides it).
     *
     * @param mensaje message to show, or null/empty to clear it
     */
    public void mostrarError(final String mensaje) {
        aviso.setText("");
        error.setText(mensaje == null ? "" : mensaje);
    }
}
