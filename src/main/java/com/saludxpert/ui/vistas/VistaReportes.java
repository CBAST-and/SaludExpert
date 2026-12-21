package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.ui.vm.ReportesViewModel;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Administrator's reports: appointment counts per doctor and per day for a date range. */
public final class VistaReportes extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ReportesViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final DatePicker desde = new DatePicker();
    private final DatePicker hasta = new DatePicker();
    private final Button generar = Componentes.botonSecundario("Generar reporte");
    private final TableView<CitasPorDoctor> tablaDoctores = new TableView<>();
    private final TableView<CitasPorDia> tablaDias = new TableView<>();

    /**
     * @param vm view model wired to the services
     */
    public VistaReportes(final ReportesViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        desde.valueProperty().bindBidirectional(vm.desde());
        desde.getStyleClass().add("sx-selector");
        desde.setPrefWidth(160);
        hasta.valueProperty().bindBidirectional(vm.hasta());
        hasta.getStyleClass().add("sx-selector");
        hasta.setPrefWidth(160);
        generar.setOnAction(e -> ejecutar());

        final HBox rango = new HBox(12, etiqueta("Desde", "sx-ayuda"), desde,
                etiqueta("Hasta", "sx-ayuda"), hasta, generar);
        rango.setAlignment(Pos.CENTER_LEFT);

        tablaDoctores.setItems(vm.porDoctor());
        tablaDoctores.setPlaceholder(etiqueta("No hay citas en ese rango.", "sx-ayuda"));
        tablaDoctores.getColumns().add(columna("Doctor", CitasPorDoctor::doctorNombre, 200));
        tablaDoctores.getColumns().add(columna("Especialidad", CitasPorDoctor::especialidad, 160));
        tablaDoctores.getColumns().add(columna("Total", r -> String.valueOf(r.total()), 70));
        tablaDoctores.getColumns().add(columna("Atendidas", r -> String.valueOf(r.atendidas()), 80));
        tablaDoctores.getColumns().add(columna("Canceladas", r -> String.valueOf(r.canceladas()), 90));
        tablaDoctores.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tablaDoctores, Priority.ALWAYS);

        tablaDias.setItems(vm.porDia());
        tablaDias.setPlaceholder(etiqueta("No hay citas en ese rango.", "sx-ayuda"));
        tablaDias.getColumns().add(columna("Fecha", d -> FECHA.format(d.fecha()), 110));
        tablaDias.getColumns().add(columna("Total", d -> String.valueOf(d.total()), 70));
        tablaDias.getColumns().add(columna("Canceladas", d -> String.valueOf(d.canceladas()), 90));
        tablaDias.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tablaDias, Priority.ALWAYS);

        final VBox cajaDoctores = new VBox(6, etiqueta("Citas por doctor", "sx-titulo-formulario"), tablaDoctores);
        VBox.setVgrow(cajaDoctores, Priority.ALWAYS);
        HBox.setHgrow(cajaDoctores, Priority.ALWAYS);
        final VBox cajaDias = new VBox(6, etiqueta("Citas por día", "sx-titulo-formulario"), tablaDias);
        VBox.setVgrow(cajaDias, Priority.ALWAYS);
        HBox.setHgrow(cajaDias, Priority.ALWAYS);

        final HBox tablas = new HBox(20, cajaDoctores, cajaDias);
        VBox.setVgrow(tablas, Priority.ALWAYS);

        getChildren().addAll(
                etiqueta("Reportes", "sx-titulo-formulario"),
                etiqueta("Elige el rango de fechas y genera el reporte de citas.", "sx-subtitulo"),
                rango,
                tablas,
                error, aviso);

        final LocalDate hoy = LocalDate.now();
        vm.desde().set(hoy.withDayOfMonth(1));
        vm.hasta().set(hoy);
        ejecutar();
    }

    private static <T> TableColumn<T, String> columna(final String titulo,
            final Function<T, String> valor, final double ancho) {
        final TableColumn<T, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
        return columna;
    }

    private void ejecutar() {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(vm::cargar, doctores ->
                aviso.setText(doctores == 0 ? "" : "Reporte generado."), error::setText);
    }
}
