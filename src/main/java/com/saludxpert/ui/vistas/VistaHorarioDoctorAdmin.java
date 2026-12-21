package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.ui.vm.HorarioDoctorAdminViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.DayOfWeek;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Administrator's per-doctor schedule section: choose a doctor, edit their shifts and save. */
public final class VistaHorarioDoctorAdmin extends VBox {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final ComboBox<Doctor> doctor = new ComboBox<>();
    private final TableView<TramoHorario> tabla = new TableView<>();
    private final ComboBox<DayOfWeek> dia = new ComboBox<>();
    private final TextField desde = new TextField();
    private final TextField hasta = new TextField();
    private final Button agregar = Componentes.botonSecundario("Agregar tramo");
    private final Button quitar = Componentes.botonPeligro("Quitar seleccionado");
    private final Button guardar = Componentes.botonPrimario("Guardar horario");

    /**
     * @param vm view model wired to the services
     */
    public VistaHorarioDoctorAdmin(final HorarioDoctorAdminViewModel vm) {
        getStyleClass().add("sx-formulario");
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        doctor.setItems(vm.doctores());
        doctor.setMaxWidth(Double.MAX_VALUE);
        doctor.getStyleClass().add("sx-selector");
        doctor.setPromptText("Selecciona un doctor...");
        doctor.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Doctor d) {
                return d == null ? "" : d.nombreCompleto() + " · " + d.especialidad().nombre();
            }

            @Override
            public Doctor fromString(final String texto) {
                return null;
            }
        });
        doctor.valueProperty().bindBidirectional(vm.doctor());

        tabla.setItems(vm.tramos());
        tabla.setPlaceholder(etiqueta("Sin horario propio: atiende en el horario del centro.", "sx-ayuda"));
        final TableColumn<TramoHorario, String> columnaDia = new TableColumn<>("Día");
        columnaDia.setCellValueFactory(f -> new SimpleStringProperty(nombreDia(f.getValue().dia())));
        columnaDia.setPrefWidth(160);
        final TableColumn<TramoHorario, String> columnaDesde = new TableColumn<>("Desde");
        columnaDesde.setCellValueFactory(f -> new SimpleStringProperty(HORA.format(f.getValue().desde())));
        final TableColumn<TramoHorario, String> columnaHasta = new TableColumn<>("Hasta");
        columnaHasta.setCellValueFactory(f -> new SimpleStringProperty(HORA.format(f.getValue().hasta())));
        tabla.getColumns().add(columnaDia);
        tabla.getColumns().add(columnaDesde);
        tabla.getColumns().add(columnaHasta);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        tabla.setMinHeight(200);

        dia.setItems(FXCollections.observableArrayList(DayOfWeek.values()));
        dia.getStyleClass().add("sx-selector");
        dia.setConverter(new StringConverter<>() {
            @Override
            public String toString(final DayOfWeek d) {
                return d == null ? "Día" : nombreDia(d);
            }

            @Override
            public DayOfWeek fromString(final String texto) {
                return null;
            }
        });
        dia.valueProperty().bindBidirectional(vm.dia());
        desde.textProperty().bindBidirectional(vm.desde());
        hasta.textProperty().bindBidirectional(vm.hasta());
        desde.setPromptText("HH:mm");
        hasta.setPromptText("HH:mm");
        desde.setPrefWidth(90);
        hasta.setPrefWidth(90);

        agregar.setOnAction(e -> ejecutar(vm::agregar));
        quitar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        quitar.setOnAction(e -> {
            final TramoHorario seleccionado = tabla.getSelectionModel().getSelectedItem();
            if (seleccionado != null) {
                vm.quitar(seleccionado);
            }
        });
        guardar.setOnAction(e -> ejecutar(vm::guardar));
        guardar.setMaxWidth(Region.USE_PREF_SIZE);
        guardar.setMinWidth(160);

        final VBox campoDia = Componentes.etiquetado("Día", dia);
        HBox.setHgrow(campoDia, Priority.ALWAYS);
        final HBox editor = new HBox(8, campoDia,
                Componentes.etiquetado("Desde", Componentes.campoSinIcono(desde)),
                etiqueta("a", "sx-ayuda"),
                Componentes.etiquetado("Hasta", Componentes.campoSinIcono(hasta)),
                agregar, quitar);
        editor.setAlignment(Pos.BOTTOM_LEFT);

        final HBox pie = new HBox(guardar);
        pie.setAlignment(Pos.CENTER_RIGHT);

        final VBox tarjeta = Componentes.tarjeta("Horario del doctor",
                "Un doctor sin tramos propios atiende en el horario del centro.",
                Componentes.etiquetado("Doctor", doctor),
                tabla, editor, pie);

        getChildren().addAll(
                etiqueta("Horario por doctor", "sx-pagina-titulo"),
                etiqueta("Un doctor sin tramos propios atiende en el horario del centro.", "sx-subtitulo"),
                tarjeta,
                error, aviso);

        doctor.valueProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                Acciones.ejecutar(vm::cargarTramos, lista -> { }, error::setText);
            }
        });
        Acciones.ejecutar(vm::cargarDoctores, lista -> { }, error::setText);
    }

    private static String nombreDia(final DayOfWeek dia) {
        final String nombre = com.saludxpert.dominio.Disponibilidad.nombre(dia);
        return Character.toUpperCase(nombre.charAt(0)) + nombre.substring(1);
    }

    private void ejecutar(final Supplier<Resultado<String>> accion) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, aviso::setText, error::setText);
    }
}
