package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.ui.vm.ConfiguracionCentroViewModel;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Form with the center configuration fields (name, time zone, booking rules and
 * weekly schedule), shared by the first-run wizard and the administrator's
 * center screen so both edit exactly the same data. Fields are labelled and laid
 * out in a two-column grid.
 */
final class FormularioCentro extends VBox {

    private final ConfiguracionCentroViewModel vm;
    private final TextField nombre = new TextField();
    private final ComboBox<String> zonaHoraria = new ComboBox<>();
    private final TextField duracionFranja = new TextField();
    private final TextField antelacionMinima = new TextField();
    private final TextField diasMaxAnticipacion = new TextField();
    private final TextField horasLimiteCancelacion = new TextField();
    private final TextField maxCitasPendientes = new TextField();

    /**
     * @param vm view model that owns the values
     */
    FormularioCentro(final ConfiguracionCentroViewModel vm) {
        super(12);
        this.vm = vm;

        nombre.setPromptText("Nombre del centro");
        duracionFranja.setPromptText("Minutos");
        antelacionMinima.setPromptText("Minutos");
        diasMaxAnticipacion.setPromptText("Días");
        horasLimiteCancelacion.setPromptText("Horas");
        maxCitasPendientes.setPromptText("Citas");
        configurarZona();

        nombre.textProperty().bindBidirectional(vm.nombre());
        zonaHoraria.valueProperty().bindBidirectional(vm.zonaHoraria());
        duracionFranja.textProperty().bindBidirectional(vm.duracionFranja());
        antelacionMinima.textProperty().bindBidirectional(vm.antelacionMinima());
        diasMaxAnticipacion.textProperty().bindBidirectional(vm.diasMaxAnticipacion());
        horasLimiteCancelacion.textProperty().bindBidirectional(vm.horasLimiteCancelacion());
        maxCitasPendientes.textProperty().bindBidirectional(vm.maxCitasPendientes());

        final GridPane cuadricula = new GridPane();
        cuadricula.setHgap(16);
        cuadricula.setVgap(12);
        for (int i = 0; i < 2; i++) {
            final ColumnConstraints mitad = new ColumnConstraints();
            mitad.setPercentWidth(50);
            mitad.setHgrow(Priority.ALWAYS);
            cuadricula.getColumnConstraints().add(mitad);
        }
        int fila = 0;
        cuadricula.add(Componentes.etiquetado("Nombre del centro", Componentes.campoSinIcono(nombre)), 0, fila, 2, 1);
        fila++;
        cuadricula.add(Componentes.etiquetado("Zona horaria (de ella salen \"hoy\" y \"ahora\")", zonaHoraria),
                0, fila, 2, 1);
        fila++;
        cuadricula.add(Componentes.etiquetado("Duración de cada cita (minutos)",
                Componentes.campoSinIcono(duracionFranja)), 0, fila);
        cuadricula.add(Componentes.etiquetado("Antelación mínima para pedir una cita (minutos)",
                Componentes.campoSinIcono(antelacionMinima)), 1, fila);
        fila++;
        cuadricula.add(Componentes.etiquetado("Días máximos de anticipación",
                Componentes.campoSinIcono(diasMaxAnticipacion)), 0, fila);
        cuadricula.add(Componentes.etiquetado("Horas límite para que un paciente cancele o mueva su cita",
                Componentes.campoSinIcono(horasLimiteCancelacion)), 1, fila);
        fila++;
        cuadricula.add(Componentes.etiquetado("Citas pendientes por paciente",
                Componentes.campoSinIcono(maxCitasPendientes)), 0, fila);

        getChildren().addAll(cuadricula, Componentes.espacio(4),
                etiqueta("Horario de atención (HH:mm)", "sx-card-titulo"));
        for (final ConfiguracionCentroViewModel.DiaEditable dia : vm.dias()) {
            getChildren().add(filaDelDia(dia));
        }
        setPadding(new Insets(0, 0, 0, 0));
    }

    /** Fills the time-zone selector, keeping the current value selectable even if unsorted. */
    private void configurarZona() {
        final List<String> zonas = new ArrayList<>(ConfiguracionCentroViewModel.zonasHorarias());
        final String actual = vm.zonaHoraria().get();
        if (actual != null && !zonas.contains(actual)) {
            zonas.add(0, actual);
        }
        zonaHoraria.setItems(FXCollections.observableArrayList(zonas));
        zonaHoraria.setMaxWidth(Double.MAX_VALUE);
        zonaHoraria.getStyleClass().add("sx-selector");
    }

    /** One row per weekday: "attends" checkbox plus start/end time fields (disabled when unchecked). */
    private static HBox filaDelDia(final ConfiguracionCentroViewModel.DiaEditable dia) {
        final CheckBox atiende = new CheckBox(dia.nombre());
        atiende.setMinWidth(110);
        atiende.setPrefWidth(110);
        atiende.selectedProperty().bindBidirectional(dia.atiende());

        final TextField desde = new TextField();
        final TextField hasta = new TextField();
        desde.textProperty().bindBidirectional(dia.desde());
        hasta.textProperty().bindBidirectional(dia.hasta());
        final HBox campoDesde = Componentes.campoSinIcono(desde);
        final HBox campoHasta = Componentes.campoSinIcono(hasta);
        for (final HBox campo : List.of(campoDesde, campoHasta)) {
            campo.setMinWidth(80);
            campo.setPrefWidth(80);
            campo.setMaxWidth(80);
            campo.disableProperty().bind(atiende.selectedProperty().not());
        }

        final HBox fila = new HBox(8, atiende, campoDesde, etiqueta("a", "sx-ayuda"), campoHasta);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }
}
