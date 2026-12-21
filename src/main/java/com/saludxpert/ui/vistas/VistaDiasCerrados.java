package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.ui.vm.DiasCerradosViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;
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
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Administrator's closed-days section: a card listing a range of closed days and
 * a card to close a day or reopen one.
 */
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
    private final Button cerrar = Componentes.botonPrimario("Cerrar día");
    private final Button reabrir = Componentes.botonPeligro("Reabrir el día seleccionado");

    /**
     * @param vm view model wired to the services
     */
    public VistaDiasCerrados(final DiasCerradosViewModel vm) {
        this.vm = vm;
        getStyleClass().add("sx-formulario");
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        desde.valueProperty().bindBidirectional(vm.desde());
        desde.getStyleClass().add("sx-selector");
        desde.setPrefWidth(170);
        hasta.valueProperty().bindBidirectional(vm.hasta());
        hasta.getStyleClass().add("sx-selector");
        hasta.setPrefWidth(170);

        tabla.setItems(vm.lista());
        tabla.setPlaceholder(etiqueta("No hay días cerrados en el rango.", "sx-ayuda"));
        final TableColumn<DiaCerrado, String> columnaFecha = new TableColumn<>("Fecha");
        columnaFecha.setCellValueFactory(f -> new SimpleStringProperty(FECHA.format(f.getValue().fecha())));
        columnaFecha.setPrefWidth(140);
        final TableColumn<DiaCerrado, String> columnaMotivo = new TableColumn<>("Motivo");
        columnaMotivo.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().motivo()));
        tabla.getColumns().add(columnaFecha);
        tabla.getColumns().add(columnaMotivo);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        tabla.getSelectionModel().selectedItemProperty().addListener(
                (obs, antes, ahora) -> vm.seleccionado().set(ahora));

        fechaNueva.valueProperty().bindBidirectional(vm.fechaNueva());
        fechaNueva.getStyleClass().add("sx-selector");
        motivo.textProperty().bindBidirectional(vm.motivo());
        motivo.setPromptText("Motivo (feriado, mantenimiento...)");
        cerrar.setOnAction(e -> ejecutar(vm::cerrar));
        cerrar.setMaxWidth(Region.USE_PREF_SIZE);
        cerrar.setMinWidth(140);
        reabrir.setOnAction(e -> ejecutar(vm::reabrir));
        reabrir.disableProperty().bind(vm.seleccionado().isNull());
        final HBox pieAlta = new HBox(10, cerrar, reabrir);
        pieAlta.setAlignment(Pos.CENTER_RIGHT);

        final Button actualizar = Componentes.botonSecundario("Actualizar");
        actualizar.setOnAction(e -> Acciones.ejecutar(vm::cargar, lista -> { }, error::setText));
        final HBox rango = new HBox(10,
                Componentes.etiquetado("Desde", desde),
                Componentes.etiquetado("Hasta", hasta),
                actualizar);
        rango.setAlignment(Pos.BOTTOM_LEFT);
        HBox.setHgrow(actualizar, Priority.NEVER);

        final VBox tarjetaLista = Componentes.tarjeta("Días cerrados",
                "Feriados y cierres del centro. Un día cerrado no ofrece citas.", rango, tabla);
        VBox.setVgrow(tarjetaLista, Priority.ALWAYS);

        final VBox tarjetaAlta = Componentes.tarjeta("Cerrar o reabrir un día",
                "Elige la fecha, escribe el motivo y ciérralo; o selecciona una fila de arriba y reábrela.",
                new HBox(12, Componentes.etiquetado("Fecha", fechaNueva),
                        Componentes.etiquetado("Motivo", motivo)),
                pieAlta);

        getChildren().addAll(
                etiqueta("Días cerrados", "sx-pagina-titulo"),
                etiqueta("Feriados y cierres del centro. Un día cerrado no ofrece citas.", "sx-subtitulo"),
                tarjetaLista,
                tarjetaAlta,
                error, aviso);

        vm.desde().set(java.time.LocalDate.now());
        vm.hasta().set(java.time.LocalDate.now().plusDays(90));
        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
    }

    private void ejecutar(final Supplier<Resultado<String>> accion) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, mensaje -> Acciones.ejecutar(vm::cargar, lista -> aviso.setText(mensaje),
                error::setText), error::setText);
    }
}
