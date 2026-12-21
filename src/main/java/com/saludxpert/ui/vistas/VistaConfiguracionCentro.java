package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.ConfiguracionCentroViewModel;
import com.saludxpert.ui.vm.Resultado;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * First-run wizard step 2: configure the center (name, time zone, booking rules
 * and weekly schedule). Same frame as the other entry screens; the fields sit in
 * a scrollable area while the error message and the buttons stay visible.
 */
public final class VistaConfiguracionCentro extends FormularioDeEntrada {

    private final ConfiguracionCentroViewModel vm;
    private final Runnable alTerminar;
    private final Button guardar = Componentes.botonPrimario("Guardar y continuar");

    /**
     * @param vm         view model bound to the fields
     * @param alTerminar what to do once the center is configured, or when "Omitir
     *                   por ahora" is pressed (the center keeps its current
     *                   configuration in that case)
     * @param alSalir    what to run when the window is closed
     */
    public VistaConfiguracionCentro(final ConfiguracionCentroViewModel vm, final Runnable alTerminar,
            final Runnable alSalir) {
        super(new PanelMarca("Ya casi", "Cuéntanos cómo atiende tu centro médico."), alSalir);
        this.vm = vm;
        this.alTerminar = alTerminar;

        final Label titulo = etiqueta("Datos del centro", "sx-titulo-formulario");
        titulo.setWrapText(true);
        final Label subtitulo = etiqueta("Paso 2 de 2. Revisa la propuesta inicial y ajústala a tu centro. "
                + "Cada día admite un tramo de atención.", "sx-subtitulo");

        final ScrollPane desplazamiento = new ScrollPane(new FormularioCentro(vm));
        desplazamiento.getStyleClass().add("sx-scroll");
        desplazamiento.setFitToWidth(true);
        desplazamiento.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazamiento.setMinHeight(0);
        VBox.setVgrow(desplazamiento, Priority.ALWAYS);

        guardar.setOnAction(e -> intentar());

        final Button omitir = Componentes.enlace("Omitir por ahora");
        omitir.setOnAction(e -> alTerminar.run());
        final javafx.scene.layout.HBox filaOmitir = new javafx.scene.layout.HBox(omitir);
        filaOmitir.setAlignment(javafx.geometry.Pos.CENTER);

        formulario.getChildren().addAll(
                Componentes.espacio(6), titulo, subtitulo, Componentes.espacio(6), desplazamiento,
                error, Componentes.espacio(4), guardar, filaOmitir);
    }

    /** Runs the save off the UI thread, disabling the button meanwhile. */
    private void intentar() {
        mostrarError("");
        guardar.setDisable(true);
        guardar.setText("Guardando…");
        Tareas.enSegundoPlano(vm::guardar, this::terminar, causa -> {
            reactivar();
            mostrarError("Ocurrió un error inesperado. Intenta de nuevo.");
        });
    }

    private void terminar(final Resultado<ConfiguracionCentro> resultado) {
        if (resultado instanceof Resultado.Exito<ConfiguracionCentro>) {
            alTerminar.run();
        } else if (resultado instanceof Resultado.Fallo<ConfiguracionCentro> fallo) {
            reactivar();
            mostrarError(fallo.mensaje());
        }
    }

    private void reactivar() {
        guardar.setDisable(false);
        guardar.setText("Guardar y continuar");
    }
}
