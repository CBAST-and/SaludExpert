package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.DoctorPublico;
import com.saludxpert.ui.vm.AgendarParaPacienteViewModel;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Reception's "book for a patient" section: find the patient, then book like the patient would. */
public final class VistaAgendarParaPaciente extends VBox {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final AgendarParaPacienteViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final TextField textoPaciente = new TextField();
    private final Button buscarPaciente = Componentes.botonSecundario("Buscar paciente");
    private final ComboBox<DatosBasicos> paciente = new ComboBox<>();
    private final ComboBox<Especialidad> especialidad = new ComboBox<>();
    private final ComboBox<DoctorPublico> doctor = new ComboBox<>();
    private final DatePicker fecha = new DatePicker();
    private final ComboBox<LocalTime> hora = new ComboBox<>();
    private final TextField motivo = new TextField();
    private final Button agendar = Componentes.botonPrimario("Agendar cita");

    /**
     * @param vm view model wired to the services
     */
    public VistaAgendarParaPaciente(final AgendarParaPacienteViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));
        setMaxWidth(680);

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

        fecha.setMaxWidth(Double.MAX_VALUE);
        fecha.getStyleClass().add("sx-selector");
        fecha.valueProperty().bindBidirectional(vm.fecha());

        hora.setItems(vm.franjas());
        hora.setMaxWidth(Double.MAX_VALUE);
        hora.getStyleClass().add("sx-selector");
        hora.setConverter(convertidor(HORA::format));
        hora.valueProperty().bindBidirectional(vm.hora());

        motivo.setPromptText("Motivo de la consulta");
        motivo.textProperty().bindBidirectional(vm.motivo());

        especialidad.valueProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                ejecutar(vm::cargarDoctores, lista -> { });
            }
        });
        doctor.valueProperty().addListener((obs, antes, ahora) -> cargarFranjasSiSePuede());
        fecha.valueProperty().addListener((obs, antes, ahora) -> cargarFranjasSiSePuede());
        agendar.setOnAction(e -> ejecutar(vm::agendar, this::citaAgendada));

        final HBox filaPaciente = new HBox(12, textoPaciente, buscarPaciente);
        filaPaciente.setAlignment(Pos.CENTER_LEFT);
        final HBox filaFechaHora = new HBox(12, conEtiqueta("Fecha", fecha), conEtiqueta("Hora", hora));

        getChildren().addAll(
                etiqueta("Agendar para un paciente", "sx-titulo-formulario"),
                etiqueta("Primero elige al paciente y después la cita.", "sx-subtitulo"),
                Componentes.espacio(4),
                filaPaciente,
                conEtiqueta("Paciente", paciente),
                conEtiqueta("Especialidad", especialidad),
                conEtiqueta("Doctor", doctor),
                filaFechaHora,
                Componentes.campoSinIcono(motivo),
                error, aviso,
                agendar);

        ejecutar(vm::cargarEspecialidades, lista -> { });
    }

    private static VBox conEtiqueta(final String titulo, final javafx.scene.Node campo) {
        final VBox caja = new VBox(4, etiqueta(titulo, "sx-ayuda"), campo);
        HBox.setHgrow(caja, Priority.ALWAYS);
        return caja;
    }

    private void cargarFranjasSiSePuede() {
        if (vm.doctor().get() != null && vm.fecha().get() != null) {
            ejecutar(vm::cargarFranjas, lista -> { });
        }
    }

    private void citaAgendada(final Cita cita) {
        final String mensaje = "Cita agendada para el " + cita.fecha() + " a las " + HORA.format(cita.hora()) + ".";
        ejecutar(vm::cargarFranjas, lista -> aviso.setText(mensaje));
    }

    private <T> void ejecutar(final java.util.function.Supplier<com.saludxpert.ui.vm.Resultado<T>> accion,
            final java.util.function.Consumer<T> alExito) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, alExito, error::setText);
    }

    private static <T> StringConverter<T> convertidor(final java.util.function.Function<T, String> etiqueta) {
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
