package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.ui.vm.MisCitasViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** "My appointments" section for patients: list own appointments, cancel or move one. */
public final class VistaMisCitas extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final MisCitasViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final TableView<CitaDetalle> tabla = new TableView<>();
    private final TextField motivo = new TextField();
    private final Button cancelar = Componentes.botonSecundario("Cancelar la cita seleccionada");
    private final DatePicker fechaNueva = new DatePicker();
    private final ComboBox<LocalTime> horaNueva = new ComboBox<>();
    private final Button mover = Componentes.botonSecundario("Mover la cita seleccionada");

    /**
     * @param vm view model wired to the services
     */
    public VistaMisCitas(final MisCitasViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.citas());
        tabla.setPlaceholder(etiqueta("Todavía no tienes citas.", "sx-ayuda"));
        tabla.getColumns().add(columna("Fecha", c -> FECHA.format(c.cita().fecha()), 100));
        tabla.getColumns().add(columna("Hora", c -> HORA.format(c.cita().hora()), 70));
        tabla.getColumns().add(columna("Doctor", CitaDetalle::doctorNombre, 180));
        tabla.getColumns().add(columna("Especialidad", CitaDetalle::especialidad, 160));
        tabla.getColumns().add(columna("Estado", c -> c.cita().estado().etiqueta(), 110));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        motivo.setPromptText("Motivo de la cancelación (opcional)");
        motivo.textProperty().bindBidirectional(vm.motivoCancelacion());
        cancelar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        cancelar.setOnAction(e -> confirmarYCancelar());

        final HBox filaCancelar = new HBox(12, motivo, cancelar);
        filaCancelar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(motivo, Priority.ALWAYS);

        fechaNueva.valueProperty().bindBidirectional(vm.fechaNueva());
        fechaNueva.getStyleClass().add("sx-selector");
        fechaNueva.setPrefWidth(160);
        horaNueva.setItems(vm.franjas());
        horaNueva.getStyleClass().add("sx-selector");
        horaNueva.setPrefWidth(120);
        horaNueva.setConverter(convertidor(HORA::format));
        horaNueva.valueProperty().bindBidirectional(vm.horaNueva());
        mover.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        mover.setOnAction(e -> confirmarYMover());

        final HBox filaMover = new HBox(12, etiqueta("Nueva fecha", "sx-ayuda"), fechaNueva,
                etiqueta("Nueva hora", "sx-ayuda"), horaNueva, mover);
        filaMover.setAlignment(Pos.CENTER_LEFT);

        tabla.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            if (ahora == null) {
                return;
            }
            if (Objects.equals(vm.fechaNueva().get(), ahora.cita().fecha())) {
                ejecutar(() -> vm.cargarFranjas(ahora), franjas -> { });
            } else {
                vm.fechaNueva().set(ahora.cita().fecha());
            }
        });
        fechaNueva.valueProperty().addListener((obs, antes, ahora) -> {
            final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
            if (ahora != null && seleccionada != null) {
                ejecutar(() -> vm.cargarFranjas(seleccionada), franjas -> { });
            }
        });

        getChildren().addAll(
                etiqueta("Mis citas", "sx-titulo-formulario"),
                etiqueta("Aquí están todas tus citas, de la más reciente a la más antigua.", "sx-subtitulo"),
                tabla,
                filaCancelar,
                filaMover,
                error, aviso);

        ejecutar(vm::cargar, lista -> { });
    }

    private static TableColumn<CitaDetalle, String> columna(final String titulo,
            final Function<CitaDetalle, String> valor, final double ancho) {
        final TableColumn<CitaDetalle, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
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

    private void confirmarYMover() {
        final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            return;
        }
        if (vm.fechaNueva().get() == null || vm.horaNueva().get() == null) {
            ejecutar(() -> vm.reprogramar(seleccionada), mensaje -> { });
            return;
        }
        final Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "Tu cita del " + FECHA.format(seleccionada.cita().fecha()) + " a las "
                        + HORA.format(seleccionada.cita().hora()) + " con " + seleccionada.doctorNombre()
                        + " se moverá al " + FECHA.format(vm.fechaNueva().get()) + " a las "
                        + HORA.format(vm.horaNueva().get()) + ".",
                ButtonType.CANCEL, ButtonType.OK);
        confirmacion.setHeaderText("¿Mover esta cita?");
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        ejecutar(() -> vm.reprogramar(seleccionada), mensaje ->
                ejecutar(vm::cargar, lista -> aviso.setText(mensaje)));
    }

    private <T> void ejecutar(final Supplier<Resultado<T>> accion, final Consumer<T> alExito) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, alExito, error::setText);
    }

    private static <T> StringConverter<T> convertidor(final Function<T, String> etiqueta) {
        return new StringConverter<>() {
            @Override
            public String toString(final T valor) {
                return valor == null ? "" : etiqueta.apply(valor);
            }

            @Override
            public T fromString(final String texto) {
                return null;
            }
        };
    }
}
