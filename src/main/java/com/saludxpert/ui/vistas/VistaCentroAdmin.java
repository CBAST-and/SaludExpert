package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.ConfiguracionCentroViewModel;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Administrator's center configuration section. The view model needs data from
 * the database, so it is built by {@code vm} on a background thread and the
 * form appears when it is ready. The content scrolls inside the shell's single
 * scroll pane.
 */
public final class VistaCentroAdmin extends VBox {

    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final VBox cuerpo = new VBox(10);

    /**
     * @param vm creates the view model (it reads the current configuration and schedule)
     */
    public VistaCentroAdmin(final Supplier<ConfiguracionCentroViewModel> vm) {
        getStyleClass().add("sx-formulario");
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));
        getChildren().addAll(
                etiqueta("Centro y horario", "sx-pagina-titulo"),
                etiqueta("Así atiende el centro: reglas de agendamiento y horario semanal.", "sx-subtitulo"),
                cuerpo, error, aviso);
        Tareas.enSegundoPlano(vm::get, this::mostrar, causa ->
                error.setText("No se pudo cargar la configuración del centro. Intenta de nuevo."));
    }

    private void mostrar(final ConfiguracionCentroViewModel modelo) {
        final Button guardar = Componentes.botonPrimario("Guardar cambios");
        guardar.setMaxWidth(Region.USE_PREF_SIZE);
        guardar.setMinWidth(160);
        guardar.setOnAction(e -> guardar(modelo, guardar));
        final HBox pie = new HBox(guardar);
        pie.setAlignment(Pos.CENTER_RIGHT);
        cuerpo.getChildren().setAll(Componentes.tarjeta("Datos del centro",
                "Los cambios se aplican a las citas que se agenden a partir de ahora.",
                new FormularioCentro(modelo), pie));
    }

    private void guardar(final ConfiguracionCentroViewModel modelo, final Button boton) {
        error.setText("");
        aviso.setText("");
        boton.setDisable(true);
        Acciones.ejecutar(modelo::guardar, (ConfiguracionCentro guardada) -> {
            boton.setDisable(false);
            aviso.setText("Configuración guardada.");
        }, mensaje -> {
            boton.setDisable(false);
            error.setText(mensaje);
        });
    }
}
