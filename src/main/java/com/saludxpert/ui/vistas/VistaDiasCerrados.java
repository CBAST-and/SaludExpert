package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.ui.vm.DiasCerradosViewModel;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Administrator's closed-days section: list a range, close a day and reopen one. */
public final class VistaDiasCerrados extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final DiasCerradosViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final DatePicker desde = new DatePicker();
    private final DatePicker hasta = new DatePicker();
    private final TableView<DiaCerrado> tabla = new TableView<>();
    private final DatePicker fechaNueva = new DatePicker();
    private final TextField motivo = new TextField();
    private final Button cerrar = Componentes.botonSecundario("Cerrar día");
    private final Button reabrir = Componentes.botonSecundario("Reabrir el día seleccionado");

    /**
     * @param vm view model wired to the services
     */
    public VistaDiasCerrados(final DiasCerradosViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        desde.valueProperty().bindBidirectional(vm.desde());
        hasta.valueProperty().bindBidirectional(vm.hasta());
        desde.setMaxWidth(180);
        hasta.setMaxWidth(180);

        tabla.setItems(vm.lista());
        tabla.setPlaceholder(etiqueta("No hay días cerrados en el rango.", "sx-ayuda"));
        final TableColumn<DiaCerrado, String> columnaFecha = new TableColumn<>("Fecha");
        columnaFecha.setCellValueFactory(f -> new SimpleStringProperty(FECHA.format(f.getValue().fecha())));
        final TableColumn<DiaCerrado, String> columnaMotivo = new TableColumn<>("Motivo");
        columnaMotivo.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().motivo()));
        tabla.getColumns().add(columnaFecha);
        tabla.getColumns().add(columnaMotivo);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setPrefHeight(240);
        tabla.getSelectionModel().selectedItemProperty().addListener(
                (obs, antes, ahora) -> vm.seleccionado().set(ahora));

        fechaNueva.valueProperty().bindBidirectional(vm.fechaNueva());
        fechaNueva.setMaxWidth(180);
        motivo.textProperty().bindBidirectional(vm.motivo());
        motivo.setPromptText("Motivo (feriado, mantenimiento...)");
        HBox.setHgrow(motivo, Priority.ALWAYS);
        cerrar.setOnAction(e -> ejecutar(vm::cerrar));
        reabrir.setOnAction(e -> ejecutar(vm::reabrir));
        reabrir.disableProperty().bind(vm.seleccionado().isNull());

        final HBox rango = new HBox(10, etiqueta("Desde", "sx-ayuda"), desde, etiqueta("Hasta", "sx-ayuda"), hasta,
                actualizarBoton());
        rango.setAlignment(Pos.CENTER_LEFT);
        final HBox alta = new HBox(10, fechaNueva, motivo, cerrar, reabrir);
        alta.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(
                etiqueta("Días cerrados", "sx-titulo-formulario"),
                etiqueta("Feriados y cierres del centro. Un día cerrado no ofrece citas.", "sx-subtitulo"),
                rango,
                tabla,
                alta,
                error, aviso);

        vm.desde().set(LocalDate.now());
        vm.hasta().set(LocalDate.now().plusDays(90));
        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
    }

    private Button actualizarBoton() {
        final Button actualizar = Componentes.botonSecundario("Actualizar");
        actualizar.setOnAction(e -> Acciones.ejecutar(vm::cargar, lista -> { }, error::setText));
        return actualizar;
    }

    private void ejecutar(final java.util.function.Supplier<com.saludxpert.ui.vm.Resultado<String>> accion) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, mensaje -> Acciones.ejecutar(vm::cargar, lista -> aviso.setText(mensaje),
                error::setText), error::setText);
    }
}
