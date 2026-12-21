package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.ui.vm.CitasDelDiaViewModel;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Reception's "appointments of the day" section: list a day and cancel with a reason. */
public final class VistaCitasDelDia extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final CitasDelDiaViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final DatePicker fecha = new DatePicker();
    private final TableView<CitaDetalle> tabla = new TableView<>();
    private final TextField motivo = new TextField();
    private final Button cancelar = Componentes.botonSecundario("Cancelar la cita seleccionada");

    /**
     * @param vm view model wired to the services
     */
    public VistaCitasDelDia(final CitasDelDiaViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        fecha.valueProperty().bindBidirectional(vm.fecha());
        fecha.setMaxWidth(220);
        fecha.getStyleClass().add("sx-selector");

        tabla.setItems(vm.citas());
        tabla.setPlaceholder(etiqueta("No hay citas ese día.", "sx-ayuda"));
        tabla.getColumns().add(columna("Hora", c -> HORA.format(c.cita().hora())));
        tabla.getColumns().add(columna("Paciente", CitaDetalle::pacienteNombre));
        tabla.getColumns().add(columna("Doctor", CitaDetalle::doctorNombre));
        tabla.getColumns().add(columna("Especialidad", CitaDetalle::especialidad));
        tabla.getColumns().add(columna("Estado", c -> c.cita().estado().etiqueta()));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        motivo.setPromptText("Motivo de la cancelación");
        motivo.textProperty().bindBidirectional(vm.motivoCancelacion());
        cancelar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        cancelar.setOnAction(e -> confirmarYCancelar());

        final HBox acciones = new HBox(12, motivo, cancelar);
        acciones.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(motivo, Priority.ALWAYS);

        getChildren().addAll(
                etiqueta("Citas del día", "sx-titulo-formulario"),
                etiqueta("Elige el día para ver todas las citas del centro.", "sx-subtitulo"),
                fecha,
                tabla,
                acciones,
                error, aviso);

        fecha.valueProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                cargar(null);
            }
        });
        vm.fecha().set(LocalDate.now());
        cargar(null);
    }

    private static TableColumn<CitaDetalle, String> columna(final String titulo,
            final java.util.function.Function<CitaDetalle, String> valor) {
        final TableColumn<CitaDetalle, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        return columna;
    }

    private void cargar(final String mensaje) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(vm::cargar, lista -> {
            if (mensaje != null) {
                aviso.setText(mensaje);
            }
        }, error::setText);
    }

    private void confirmarYCancelar() {
        final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            return;
        }
        final Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "Se cancelará la cita del " + FECHA.format(seleccionada.cita().fecha()) + " a las "
                        + HORA.format(seleccionada.cita().hora()) + " de " + seleccionada.pacienteNombre()
                        + " con " + seleccionada.doctorNombre() + ".",
                ButtonType.CANCEL, ButtonType.OK);
        confirmacion.setHeaderText("¿Cancelar esta cita?");
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(() -> vm.cancelar(seleccionada), this::cargar, error::setText);
    }
}
