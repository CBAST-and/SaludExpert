package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.EsperaDetalle;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.DoctorPublico;
import com.saludxpert.ui.vm.ListaEsperaViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Reception's "waiting list" section: add a patient and remove entries once booked. */
public final class VistaListaEspera extends VBox {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ListaEsperaViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final TextField textoPaciente = new TextField();
    private final Button buscarPaciente = Componentes.botonSecundario("Buscar paciente");
    private final ComboBox<DatosBasicos> paciente = new ComboBox<>();
    private final ComboBox<Especialidad> especialidad = new ComboBox<>();
    private final ComboBox<DoctorPublico> doctor = new ComboBox<>();
    private final TextField nota = new TextField();
    private final Button agregar = Componentes.botonSecundario("Agregar a la lista");
    private final TableView<EsperaDetalle> tabla = new TableView<>();
    private final Button quitar = Componentes.botonSecundario("Quitar de la lista");

    /**
     * @param vm view model wired to the services
     */
    public VistaListaEspera(final ListaEsperaViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        textoPaciente.textProperty().bindBidirectional(vm.textoPaciente());
        textoPaciente.setPromptText("Nombre o cédula del paciente");
        HBox.setHgrow(textoPaciente, Priority.ALWAYS);
        buscarPaciente.setOnAction(e -> ejecutar(vm::buscarPaciente, lista -> { }));
        paciente.setItems(vm.resultados());
        paciente.setMaxWidth(Double.MAX_VALUE);
        paciente.getStyleClass().add("sx-selector");
        paciente.setConverter(convertidor(p -> p.nombre() + " " + p.apellido() + " · " + p.cedula().formateada()));
        paciente.valueProperty().bindBidirectional(vm.paciente());

        especialidad.setItems(vm.especialidades());
        especialidad.setMaxWidth(Double.MAX_VALUE);
        especialidad.getStyleClass().add("sx-selector");
        especialidad.setConverter(convertidor(Especialidad::nombre));
        especialidad.valueProperty().bindBidirectional(vm.especialidad());

        doctor.setItems(vm.doctores());
        doctor.setMaxWidth(Double.MAX_VALUE);
        doctor.getStyleClass().add("sx-selector");
        doctor.setConverter(convertidor(d -> d.nombreCompleto() + " · " + d.especialidad().nombre()));
        doctor.valueProperty().bindBidirectional(vm.doctor());

        nota.setPromptText("Nota para el personal (opcional)");
        nota.textProperty().bindBidirectional(vm.nota());

        especialidad.valueProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                ejecutar(vm::cargarDoctores, lista -> { });
            }
        });
        agregar.setOnAction(e -> ejecutar(vm::agregar, mensaje -> recargar(mensaje)));

        final HBox filaPaciente = new HBox(12, textoPaciente, buscarPaciente);
        filaPaciente.setAlignment(Pos.CENTER_LEFT);
        final HBox filaEspecialidad = new HBox(12, conEtiqueta("Especialidad", especialidad),
                conEtiqueta("Doctor (opcional)", doctor));
        final HBox filaNota = new HBox(12, nota, agregar);
        filaNota.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(nota, Priority.ALWAYS);

        tabla.setItems(vm.lista());
        tabla.setPlaceholder(etiqueta("La lista de espera está vacía.", "sx-ayuda"));
        tabla.getColumns().add(columna("Paciente", EsperaDetalle::pacienteNombre, 200));
        tabla.getColumns().add(columna("Especialidad", EsperaDetalle::especialidad, 150));
        tabla.getColumns().add(columna("Doctor", e -> e.doctorNombre() == null ? "Cualquiera" : e.doctorNombre(),
                180));
        tabla.getColumns().add(columna("Nota", e -> e.espera().nota() == null ? "" : e.espera().nota(), 200));
        tabla.getColumns().add(columna("Solicitada", e -> FECHA_HORA.format(e.espera().creadaEn()), 130));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        quitar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        quitar.setOnAction(e -> {
            final EsperaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
            if (seleccionada != null) {
                ejecutar(() -> vm.quitar(seleccionada), mensaje -> recargar(mensaje));
            }
        });

        getChildren().addAll(
                etiqueta("Lista de espera", "sx-titulo-formulario"),
                etiqueta("Agrega al paciente que espera un cupo y quítalo cuando ya esté agendado.", "sx-subtitulo"),
                Componentes.espacio(4),
                filaPaciente,
                conEtiqueta("Paciente", paciente),
                filaEspecialidad,
                filaNota,
                Componentes.espacio(8),
                etiqueta("En espera", "sx-titulo-formulario"),
                tabla,
                quitar,
                error, aviso);

        ejecutar(vm::cargarEspecialidades, lista -> { });
        ejecutar(vm::cargarLista, lista -> { });
    }

    private static VBox conEtiqueta(final String titulo, final Node campo) {
        final VBox caja = new VBox(4, etiqueta(titulo, "sx-ayuda"), campo);
        HBox.setHgrow(caja, Priority.ALWAYS);
        return caja;
    }

    private static <T> TableColumn<T, String> columna(final String titulo, final Function<T, String> valor,
            final double ancho) {
        final TableColumn<T, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
        return columna;
    }

    private void recargar(final String mensaje) {
        ejecutar(vm::cargarLista, lista -> aviso.setText(mensaje));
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
