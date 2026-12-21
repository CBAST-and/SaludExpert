package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.ui.vm.AuditoriaViewModel;
import java.time.format.DateTimeFormatter;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Administrator's audit section: the most recent audit lines. */
public final class VistaAuditoria extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final AuditoriaViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final TableView<RegistroAuditoria> tabla = new TableView<>();
    private final Button actualizar = Componentes.botonSecundario("Actualizar");

    /**
     * @param vm view model wired to the services
     */
    public VistaAuditoria(final AuditoriaViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.registros());
        tabla.setPlaceholder(etiqueta("No hay registros de auditoría.", "sx-ayuda"));
        tabla.getColumns().add(columna("Fecha", r -> FECHA.format(r.creadoEn())));
        tabla.getColumns().add(columna("Usuario", r -> r.usuarioId() == null ? "-" : String.valueOf(r.usuarioId())));
        tabla.getColumns().add(columna("Acción", r -> r.accion().name()));
        tabla.getColumns().add(columna("Entidad", r -> r.entidad() + (r.entidadId() == null ? "" : " #" + r.entidadId())));
        tabla.getColumns().add(columna("Detalle", r -> r.detalle() == null ? "" : r.detalle()));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        actualizar.setOnAction(e -> {
            error.setText("");
            Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
        });

        getChildren().addAll(
                etiqueta("Auditoría", "sx-titulo-formulario"),
                etiqueta("Las " + AuditoriaViewModel.LIMITE + " líneas más recientes. Solo se agregan líneas: nunca se editan ni se borran.",
                        "sx-subtitulo"),
                actualizar,
                tabla,
                error);

        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
    }

    private static TableColumn<RegistroAuditoria, String> columna(final String titulo,
            final java.util.function.Function<RegistroAuditoria, String> valor) {
        final TableColumn<RegistroAuditoria, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        return columna;
    }
}
