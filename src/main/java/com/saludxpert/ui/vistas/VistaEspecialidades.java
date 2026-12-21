package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Especialidad;
import com.saludxpert.ui.vm.EspecialidadesViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.util.function.Supplier;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Administrator's specialty section: list, create, edit and delete. */
public final class VistaEspecialidades extends VBox {

    private final EspecialidadesViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final TableView<Especialidad> tabla = new TableView<>();
    private final TextField nombre = new TextField();
    private final TextField descripcion = new TextField();
    private final Button guardar = Componentes.botonPrimario("Guardar");
    private final Button nueva = Componentes.botonSecundario("Nueva");
    private final Button eliminar = Componentes.botonPeligro("Eliminar");

    /**
     * @param vm view model wired to the services
     */
    public VistaEspecialidades(final EspecialidadesViewModel vm) {
        this.vm = vm;
        getStyleClass().add("sx-formulario");
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.lista());
        tabla.setPlaceholder(etiqueta("Todavía no hay especialidades.", "sx-ayuda"));
        final TableColumn<Especialidad, String> columnaNombre = new TableColumn<>("Especialidad");
        columnaNombre.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().nombre()));
        columnaNombre.setPrefWidth(240);
        final TableColumn<Especialidad, String> columnaDescripcion = new TableColumn<>("Descripción");
        columnaDescripcion.setCellValueFactory(f -> new SimpleStringProperty(
                f.getValue().descripcion() == null ? "" : f.getValue().descripcion()));
        columnaDescripcion.setPrefWidth(420);
        tabla.getColumns().add(columnaNombre);
        tabla.getColumns().add(columnaDescripcion);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setMinHeight(220);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        tabla.getSelectionModel().selectedItemProperty().addListener(
                (obs, antes, ahora) -> vm.seleccionada().set(ahora));

        nombre.textProperty().bindBidirectional(vm.nombre());
        nombre.setPromptText("Nombre de la especialidad");
        descripcion.textProperty().bindBidirectional(vm.descripcion());
        descripcion.setPromptText("Descripción (opcional)");

        guardar.setOnAction(e -> ejecutar(vm::guardar));
        guardar.setMaxWidth(Region.USE_PREF_SIZE);
        guardar.setMinWidth(140);
        nueva.setOnAction(e -> {
            vm.limpiar();
            tabla.getSelectionModel().clearSelection();
        });
        eliminar.setOnAction(e -> ejecutar(vm::eliminar));
        eliminar.disableProperty().bind(vm.seleccionada().isNull());

        final HBox campos = new HBox(16,
                Componentes.etiquetado("Especialidad", Componentes.campoSinIcono(nombre)),
                Componentes.etiquetado("Descripción", Componentes.campoSinIcono(descripcion)));
        campos.setAlignment(Pos.BOTTOM_LEFT);
        final HBox botones = new HBox(10, guardar, nueva, eliminar);
        botones.setAlignment(Pos.CENTER_RIGHT);

        final VBox tarjeta = Componentes.tarjeta("Especialidades",
                "Elige una fila para editarla, o escribe una nueva.",
                tabla, campos, botones);
        VBox.setVgrow(tarjeta, Priority.ALWAYS);

        getChildren().addAll(
                etiqueta("Especialidades", "sx-pagina-titulo"),
                etiqueta("Catálogo de especialidades médicas que se ofrecen en el centro.", "sx-subtitulo"),
                tarjeta,
                error, aviso);

        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
    }

    private void ejecutar(final Supplier<Resultado<String>> accion) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, mensaje -> Acciones.ejecutar(vm::cargar, lista -> aviso.setText(mensaje),
                error::setText), error::setText);
    }
}
