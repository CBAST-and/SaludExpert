package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.ui.AgendaPdf;
import com.saludxpert.ui.vm.CitasDelDiaViewModel;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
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
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

/** Reception's "appointments of the day" section: list a day, cancel with a reason or move one. */
public final class VistaCitasDelDia extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final CitasDelDiaViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final DatePicker fecha = new DatePicker();
    private final Button exportar = Componentes.botonSecundario("Exportar a PDF");
    private final TableView<CitaDetalle> tabla = new TableView<>();
    private final TextField motivo = new TextField();
    private final Button cancelar = Componentes.botonSecundario("Cancelar la cita seleccionada");
    private final DatePicker fechaNueva = new DatePicker();
    private final ComboBox<LocalTime> horaNueva = new ComboBox<>();
    private final Button mover = Componentes.botonSecundario("Mover la cita seleccionada");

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
        exportar.setOnAction(e -> exportar());

        tabla.setItems(vm.citas());
        tabla.setPlaceholder(etiqueta("No hay citas ese día.", "sx-ayuda"));
        tabla.getColumns().add(columna("Hora", c -> HORA.format(c.cita().hora()), 70));
        tabla.getColumns().add(columna("Paciente", CitaDetalle::pacienteNombre, 180));
        tabla.getColumns().add(columna("Doctor", CitaDetalle::doctorNombre, 180));
        tabla.getColumns().add(columna("Especialidad", CitaDetalle::especialidad, 150));
        tabla.getColumns().add(columna("Estado", c -> c.cita().estado().etiqueta(), 110));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        motivo.setPromptText("Motivo de la cancelación");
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

        getChildren().addAll(
                etiqueta("Citas del día", "sx-titulo-formulario"),
                etiqueta("Elige el día para ver todas las citas del centro.", "sx-subtitulo"),
                new HBox(10, fecha, exportar),
                tabla,
                filaCancelar,
                filaMover,
                error, aviso);

        fecha.valueProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                cargar(null);
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            if (ahora == null) {
                return;
            }
            if (Objects.equals(vm.fechaNueva().get(), ahora.cita().fecha())) {
                Acciones.ejecutar(() -> vm.cargarFranjas(ahora), franjas -> { }, error::setText);
            } else {
                vm.fechaNueva().set(ahora.cita().fecha());
            }
        });
        fechaNueva.valueProperty().addListener((obs, antes, ahora) -> {
            final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
            if (ahora != null && seleccionada != null) {
                Acciones.ejecutar(() -> vm.cargarFranjas(seleccionada), franjas -> { }, error::setText);
            }
        });
        vm.fecha().set(LocalDate.now());
        cargar(null);
    }

    private static TableColumn<CitaDetalle, String> columna(final String titulo,
            final Function<CitaDetalle, String> valor, final double ancho) {
        final TableColumn<CitaDetalle, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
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

    private void exportar() {
        if (vm.fecha().get() == null) {
            error.setText("Selecciona una fecha.");
            return;
        }
        final FileChooser selector = new FileChooser();
        selector.setTitle("Exportar las citas del día");
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        selector.setInitialFileName("citas-" + vm.fecha().get() + ".pdf");
        final File archivo = selector.showSaveDialog(getScene().getWindow());
        if (archivo == null) {
            return;
        }
        try {
            AgendaPdf.escribir(archivo.toPath(), vm.fecha().get(), "Citas del día", List.copyOf(tabla.getItems()));
            error.setText("");
            aviso.setText("Citas exportadas a " + archivo.getName() + ".");
        } catch (IOException e) {
            error.setText("No se pudo escribir el archivo. Prueba con otra carpeta.");
        }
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

    private void confirmarYMover() {
        final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            return;
        }
        if (vm.fechaNueva().get() == null || vm.horaNueva().get() == null) {
            Acciones.ejecutar(() -> vm.reprogramar(seleccionada), mensaje -> { }, error::setText);
            return;
        }
        final Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "La cita del " + FECHA.format(seleccionada.cita().fecha()) + " a las "
                        + HORA.format(seleccionada.cita().hora()) + " de " + seleccionada.pacienteNombre()
                        + " con " + seleccionada.doctorNombre() + " se moverá al "
                        + FECHA.format(vm.fechaNueva().get()) + " a las " + HORA.format(vm.horaNueva().get()) + ".",
                ButtonType.CANCEL, ButtonType.OK);
        confirmacion.setHeaderText("¿Mover esta cita?");
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(() -> vm.reprogramar(seleccionada), mensaje -> cargar(mensaje), error::setText);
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
