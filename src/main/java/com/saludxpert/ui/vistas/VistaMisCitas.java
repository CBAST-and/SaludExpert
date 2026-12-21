package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.ui.vm.MisCitasViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** "My appointments" section for patients: list own appointments and cancel one. */
public final class VistaMisCitas extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final MisCitasViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final TableView<CitaDetalle> tabla = new TableView<>();
    private final TextField motivo = new TextField();
    private final Button cancelar = Componentes.botonSecundario("Cancelar la cita seleccionada");

    /**
     * @param vm view model wired to the services
     */
    public VistaMisCitas(final MisCitasViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.citas());
        tabla.setPlaceholder(etiqueta("Todavía no tienes citas.", "sx-ayuda"));
        tabla.getColumns().add(columna("Fecha", c -> FECHA.format(c.cita().fecha())));
        tabla.getColumns().add(columna("Hora", c -> HORA.format(c.cita().hora())));
        tabla.getColumns().add(columna("Doctor", CitaDetalle::doctorNombre));
        tabla.getColumns().add(columna("Especialidad", CitaDetalle::especialidad));
        tabla.getColumns().add(columna("Estado", c -> c.cita().estado().etiqueta()));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        motivo.setPromptText("Motivo de la cancelación (opcional)");
        motivo.textProperty().bindBidirectional(vm.motivoCancelacion());
        cancelar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        cancelar.setOnAction(e -> confirmarYCancelar());

        final HBox acciones = new HBox(12, motivo, cancelar);
        acciones.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(motivo, Priority.ALWAYS);

        getChildren().addAll(
                etiqueta("Mis citas", "sx-titulo-formulario"),
                etiqueta("Aquí están todas tus citas, de la más reciente a la más antigua.", "sx-subtitulo"),
                tabla,
                acciones,
                error, aviso);

        ejecutar(vm::cargar, lista -> { });
    }

    private static TableColumn<CitaDetalle, String> columna(final String titulo,
            final java.util.function.Function<CitaDetalle, String> valor) {
        final TableColumn<CitaDetalle, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        return columna;
    }

    private void confirmarYCancelar() {
        final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            return;
        }
        final Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "Se cancelará tu cita del " + FECHA.format(seleccionada.cita().fecha()) + " a las "
                        + HORA.format(seleccionada.cita().hora()) + " con " + seleccionada.doctorNombre() + ".",
                ButtonType.CANCEL, ButtonType.OK);
        confirmacion.setHeaderText("¿Cancelar esta cita?");
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        ejecutar(() -> vm.cancelar(seleccionada), mensaje ->
                ejecutar(vm::cargar, lista -> aviso.setText(mensaje)));
    }

    private <T> void ejecutar(final Supplier<Resultado<T>> accion, final Consumer<T> alExito) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, alExito, error::setText);
    }
}
