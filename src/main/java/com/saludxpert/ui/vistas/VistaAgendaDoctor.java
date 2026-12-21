package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.servicios.FichaPaciente;
import com.saludxpert.ui.vm.AgendaDoctorViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Doctor agenda: appointments of a day with attention actions and the patient record. */
public final class VistaAgendaDoctor extends VBox {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AgendaDoctorViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final DatePicker fecha = new DatePicker();
    private final TableView<CitaDetalle> tabla = new TableView<>();
    private final TextField motivo = new TextField();
    private final Button iniciar = Componentes.botonSecundario("Iniciar atención");
    private final Button finalizar = Componentes.botonSecundario("Finalizar atención");
    private final Button cancelar = Componentes.botonSecundario("Cancelar cita");
    private final Button ficha = Componentes.botonSecundario("Ver ficha");

    /**
     * @param vm view model wired to the services
     */
    public VistaAgendaDoctor(final AgendaDoctorViewModel vm) {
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
        tabla.getColumns().add(columna("Motivo", c -> c.cita().motivo()));
        tabla.getColumns().add(columna("Estado", c -> c.cita().estado().etiqueta()));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        motivo.setPromptText("Motivo de la cancelación");
        motivo.textProperty().bindBidirectional(vm.motivoCancelacion());

        iniciar.setOnAction(e -> conSeleccion(c -> ejecutar(() -> vm.iniciar(c), m -> recargar(m))));
        finalizar.setOnAction(e -> conSeleccion(c -> ejecutar(() -> vm.finalizar(c), m -> recargar(m))));
        cancelar.setOnAction(e -> conSeleccion(c -> ejecutar(() -> vm.cancelar(c), m -> recargar(m))));
        ficha.setOnAction(e -> conSeleccion(this::mostrarFicha));

        final HBox acciones = new HBox(10, iniciar, finalizar, cancelar, ficha);
        acciones.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(
                etiqueta("Agenda del día", "sx-titulo-formulario"),
                etiqueta("Elige el día y actúa sobre cada cita.", "sx-subtitulo"),
                fecha,
                tabla,
                motivo,
                acciones,
                error, aviso);

        tabla.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> actualizarBotones());
        fecha.valueProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                ejecutar(vm::cargar, lista -> { });
            }
        });
        vm.fecha().set(LocalDate.now());
        ejecutar(vm::cargar, lista -> { });
    }

    private static TableColumn<CitaDetalle, String> columna(final String titulo,
            final java.util.function.Function<CitaDetalle, String> valor) {
        final TableColumn<CitaDetalle, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        return columna;
    }

    private void actualizarBotones() {
        final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
        final EstadoCita estado = seleccionada == null ? null : seleccionada.cita().estado();
        iniciar.setDisable(estado != EstadoCita.PENDIENTE);
        finalizar.setDisable(estado != EstadoCita.EN_CURSO);
        cancelar.setDisable(estado != EstadoCita.PENDIENTE);
        ficha.setDisable(seleccionada == null);
    }

    private void conSeleccion(final Consumer<CitaDetalle> accion) {
        final CitaDetalle seleccionada = tabla.getSelectionModel().getSelectedItem();
        if (seleccionada != null) {
            accion.accept(seleccionada);
        }
    }

    private void recargar(final String mensaje) {
        ejecutar(vm::cargar, lista -> aviso.setText(mensaje));
    }

    private void mostrarFicha(final CitaDetalle cita) {
        ejecutar(() -> vm.ficha(cita), this::dialogoDeFicha);
    }

    private void dialogoDeFicha(final FichaPaciente ficha) {
        final VBox contenido = new VBox(6,
                etiqueta("Datos básicos", "sx-titulo-formulario"),
                etiqueta("Nombre: " + ficha.basicos().nombre() + " " + ficha.basicos().apellido(), "sx-subtitulo"),
                etiqueta("Cédula: " + ficha.basicos().cedula().formateada(), "sx-subtitulo"),
                etiqueta("Teléfono: " + ficha.basicos().telefono().formateado(), "sx-subtitulo"),
                etiqueta("Nacimiento: " + ficha.basicos().fechaNacimiento(), "sx-subtitulo"),
                etiqueta("Seguro: " + texto(ficha.basicos().nombreSeguro()), "sx-subtitulo"),
                etiqueta("Dirección: " + texto(ficha.basicos().direccion()), "sx-subtitulo"),
                Componentes.espacio(6),
                etiqueta("Datos clínicos", "sx-titulo-formulario"));
        if (ficha.clinicos() == null) {
            contenido.getChildren().add(etiqueta("No tienes permiso para ver los datos clínicos.", "sx-ayuda"));
        } else {
            contenido.getChildren().addAll(
                    etiqueta("Estatura: " + texto(ficha.clinicos().estaturaCm()) + " cm", "sx-subtitulo"),
                    etiqueta("Peso: " + texto(ficha.clinicos().pesoLb()) + " lb", "sx-subtitulo"),
                    etiqueta("Tipo de sangre: "
                            + (ficha.clinicos().tipoSangre() == null ? "-" : ficha.clinicos().tipoSangre().etiqueta()),
                            "sx-subtitulo"),
                    etiqueta("Enfermedades: " + texto(ficha.clinicos().enfermedades()), "sx-subtitulo"),
                    etiqueta("Antecedentes: " + texto(ficha.clinicos().antecedentes()), "sx-subtitulo"));
        }
        final Dialog<Void> dialogo = new Dialog<>();
        dialogo.setTitle("Ficha del paciente");
        dialogo.setHeaderText("Ficha del " + FECHA.format(LocalDate.now()));
        dialogo.getDialogPane().setContent(contenido);
        dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialogo.showAndWait();
    }

    private static String texto(final Object valor) {
        return valor == null ? "-" : String.valueOf(valor);
    }

    private <T> void ejecutar(final Supplier<Resultado<T>> accion, final Consumer<T> alExito) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, alExito, error::setText);
    }
}
