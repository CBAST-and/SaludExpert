package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Screen that explains why the application could not start and offers retry or exit. */
public final class VistaError extends StackPane {

    /**
     * @param mensaje   user-facing explanation of the failure
     * @param reintentar what to run when "Reintentar" is pressed
     * @param salir     what to run when "Salir" is pressed
     */
    public VistaError(final String mensaje, final Runnable reintentar, final Runnable salir) {
        getStyleClass().add("sx-degradado");
        setMinSize(VistaCarga.ANCHO, VistaCarga.ALTO);
        setPrefSize(VistaCarga.ANCHO, VistaCarga.ALTO);

        final Label titulo = etiqueta("No se pudo iniciar SaludXpert", "sx-titulo-formulario");
        titulo.setStyle("-fx-font-size: 24px;");
        titulo.setWrapText(true);
        final Label detalle = etiqueta(mensaje, "sx-subtitulo");
        detalle.setStyle("-fx-font-size: 15px; -fx-text-fill: -sx-ink;");
        final Label ayuda = etiqueta("Revisa que el servidor de base de datos esté en marcha y que la configuración sea "
                + "correcta (config/application.local.properties o ~/.saludxpert/application.properties).", "sx-ayuda");

        final Button botonReintentar = Componentes.botonPrimario("Reintentar");
        botonReintentar.setMaxWidth(Double.MAX_VALUE);
        botonReintentar.setOnAction(e -> reintentar.run());
        final Button botonSalir = Componentes.botonSecundario("Salir");
        botonSalir.setOnAction(e -> salir.run());
        botonSalir.setCancelButton(true);
        final HBox botones = new HBox(12, botonReintentar, botonSalir);
        botones.setAlignment(Pos.CENTER_LEFT);

        final VBox tarjeta = new VBox(14, titulo, detalle, ayuda, Componentes.espacio(6), botones);
        tarjeta.getStyleClass().add("sx-tarjeta");
        tarjeta.setPadding(new Insets(32));
        tarjeta.setMaxWidth(560);
        tarjeta.setMaxHeight(Region.USE_PREF_SIZE);
        getChildren().add(tarjeta);
    }
}
