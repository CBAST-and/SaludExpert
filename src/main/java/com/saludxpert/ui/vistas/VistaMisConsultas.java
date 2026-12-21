package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.ConsultaDetalle;
import com.saludxpert.ui.vm.MisConsultasViewModel;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** "My consultations" section for patients: the doctor's notes and instructions, read-only. */
public final class VistaMisConsultas extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final MisConsultasViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final TableView<ConsultaDetalle> tabla = new TableView<>();
    private final TextArea notas = new TextArea();
    private final TextArea indicaciones = new TextArea();

    /**
     * @param vm view model wired to the services
     */
    public VistaMisConsultas(final MisConsultasViewModel vm) {
        this.vm = vm;
        setSpacing(8);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.consultas());
        tabla.setPlaceholder(etiqueta("Todavía no tienes consultas registradas.", "sx-ayuda"));
        tabla.getColumns().add(columna("Fecha", c -> FECHA.format(c.fecha()), 100));
        tabla.getColumns().add(columna("Hora", c -> HORA.format(c.hora()), 70));
        tabla.getColumns().add(columna("Doctor", ConsultaDetalle::doctorNombre, 200));
        tabla.getColumns().add(columna("Especialidad", ConsultaDetalle::especialidad, 180));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        notas.setEditable(false);
        notas.setWrapText(true);
        notas.setPrefRowCount(4);
        indicaciones.setEditable(false);
        indicaciones.setWrapText(true);
        indicaciones.setPrefRowCount(2);

        tabla.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> mostrar(ahora));

        getChildren().addAll(
                etiqueta("Mis consultas", "sx-titulo-formulario"),
                etiqueta("Selecciona una consulta para leer lo que dejó el doctor.", "sx-subtitulo"),
                tabla,
                etiqueta("Notas", "sx-ayuda"), notas,
                etiqueta("Indicaciones", "sx-ayuda"), indicaciones,
                error);

        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
    }

    private static TableColumn<ConsultaDetalle, String> columna(final String titulo,
            final Function<ConsultaDetalle, String> valor, final double ancho) {
        final TableColumn<ConsultaDetalle, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
        return columna;
    }

    private void mostrar(final ConsultaDetalle detalle) {
        notas.setText(detalle == null ? "" : detalle.consulta().notas());
        indicaciones.setText(detalle == null || detalle.consulta().indicaciones() == null
                ? "" : detalle.consulta().indicaciones());
    }
}
