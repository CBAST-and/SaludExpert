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
 * Base de las pantallas de entrada de dos mitades (panel de marca a la izquierda y formulario blanco a la derecha):
 * dibuja el marco, el botón de cerrar y el área de mensajes, y deja a cada pantalla solo sus campos.
 */
abstract class FormularioDeEntrada extends HBox {

    protected final Label error = Componentes.etiqueta("", "sx-error");
    protected final Label aviso = Componentes.etiqueta("", "sx-aviso");
    protected final VBox formulario = new VBox(14);

    FormularioDeEntrada(final PanelMarca marca, final Runnable alSalir) {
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

        Componentes.hacerArrastrable(marca);
        Componentes.hacerArrastrable(barra);
        setMinSize(PanelMarca.ANCHO * 2, PanelMarca.ALTO);
        setPrefSize(PanelMarca.ANCHO * 2, PanelMarca.ALTO);
        getChildren().addAll(marca, derecha);
    }

    /** Muestra un mensaje de error (vacío lo oculta). */
    public void mostrarError(final String mensaje) {
        aviso.setText("");
        error.setText(mensaje == null ? "" : mensaje);
    }
}
